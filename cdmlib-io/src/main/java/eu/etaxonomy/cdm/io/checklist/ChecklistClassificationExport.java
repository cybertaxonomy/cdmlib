/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import eu.etaxonomy.cdm.common.monitor.IProgressMonitor;
import eu.etaxonomy.cdm.io.common.TaxonNodeOutStreamPartitioner;
import eu.etaxonomy.cdm.io.out.TaxonNodeFilterExportBase;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.model.term.TermTree;
import eu.etaxonomy.cdm.persistence.dao.term.ITermTreeDao;
import eu.etaxonomy.cdm.persistence.dto.TermDto;

/**
 * Tabular checklist export of taxon names for a classification or subtree.
 *
 * @author muellera
 * @since 14.12.2026
 */
@Component
public class ChecklistClassificationExport
        extends TaxonNodeFilterExportBase<ChecklistExportConfigurator, ChecklistExportState> {

    private static final long serialVersionUID = 5128834017745209184L;
    private static final Logger logger = LogManager.getLogger();

    private static final int TICKS_DATA = 90;
    private static final int TICKS_WRITE = 10;
    private static final int TICKS_TOTAL = TICKS_DATA + TICKS_WRITE;

    @Autowired
    private ChecklistRowFactory rowFactory;

    @Autowired
    private ITermTreeDao termTreeDao;

    public ChecklistClassificationExport() {
        this.ioName = this.getClass().getSimpleName();
    }

    @Override
    @Transactional(readOnly = true)
    protected void doInvoke(ChecklistExportState state) {
        IProgressMonitor monitor = state.getCurrentIoProgressMonitor();
        monitor.beginTask("Checklist Export", TICKS_TOTAL);
        ChecklistExportConfigurator config = state.getConfig();
        resolveDistributionTermFilters(config);

        try {
            TaxonNodeOutStreamPartitioner<ChecklistExportState> partitioner =
                    TaxonNodeOutStreamPartitioner.NewInstance(
                            this, state, config.getTaxonNodeFilter(),
                            100, monitor, TICKS_DATA, propertyPaths(config));

            TaxonNode node = partitioner.next();
            int nodesProcessed = 0;
            while (node != null) {
                if (monitor.isCanceled()) {
                    logger.info("Checklist export cancelled after {} nodes", nodesProcessed);
                    return;
                }
                nodesProcessed++;
                handleNode(node, state, config);
                node = partitioner.next();
            }
            logger.info("Processed {} taxon nodes for checklist export", nodesProcessed);
        } catch (Exception e) {
            state.getResult().addException(e, "Unhandled error during checklist export: " + e.getMessage());
            monitor.warning("Export failed: " + e.getMessage(), e);
            logger.error("Checklist export failed", e);
        } finally {
            state.getProcessor().createFinalResult(monitor, TICKS_WRITE);
            monitor.done();
        }
    }

    private void handleNode(TaxonNode node, ChecklistExportState state, ChecklistExportConfigurator config) {
        ChecklistRow accepted = rowFactory.createAcceptedRow(node, config);
        if (accepted == null) {
            return;
        }

        Taxon taxon = node.getTaxon();
        List<ChecklistRow> synonymRows = rowFactory.createSynonymRows(taxon, config);
        List<ChecklistRow> relatedRows = rowFactory.createRelatedNameRows(taxon, config);

        if (config.isIncludeFamily()) {
            applyFamily(state.resolveFamily(node), accepted, synonymRows, relatedRows);
        }
        if (config.isIncludeGenus()) {
            String treeGenus = state.resolveGenus(node);
            applyGenus(treeGenus, accepted, synonymRows, relatedRows);
            warnIfGenusMismatch(state, node, treeGenus);
        }

        List<ChecklistRow> withSynonymLayoutRelated = new ArrayList<>();
        List<ChecklistRow> separateRelated = new ArrayList<>();

        if (config.relatedNamesFollowSynonymLayout()) {
            withSynonymLayoutRelated.addAll(relatedRows);
        } else if (config.needsRelatedNameTable()) {
            separateRelated.addAll(relatedRows);
        }

        ChecklistSynonymLayout layout = config.getSynonymLayout();
        boolean hasInlineSynonymContent = config.isDoSynonyms() || !withSynonymLayoutRelated.isEmpty();

        if (!hasInlineSynonymContent || layout == ChecklistSynonymLayout.SEPARATE_TABLE) {
            state.addAccepted(accepted);
            for (ChecklistRow syn : synonymRows) {
                state.addSynonym(syn);
            }
            for (ChecklistRow related : withSynonymLayoutRelated) {
                // WITH_SYNONYMS + SEPARATE_TABLE → synonyms table
                state.addSynonym(related);
            }
        } else if (layout == ChecklistSynonymLayout.BELOW_TAXON) {
            state.addAccepted(accepted);
            for (ChecklistRow syn : synonymRows) {
                state.addAccepted(syn);
            }
            for (ChecklistRow related : withSynonymLayoutRelated) {
                state.addAccepted(related);
            }
        } else { // BELOW_TAXON_LIST
            state.addAccepted(accepted);
            state.addDeferredTrailing(synonymRows);
            state.addDeferredTrailing(withSynonymLayoutRelated);
        }

        for (ChecklistRow related : separateRelated) {
            state.addRelatedName(related);
        }

        if (config.isIncludeDistributions()) {
            state.addDistributions(rowFactory.createDistributionRows(taxon, config));
        }
    }

    private static List<String> propertyPaths(ChecklistExportConfigurator config) {
        List<String> paths = new ArrayList<>(Arrays.asList("taxon", "taxon.name"));
        if (config.needsDistributionData()) {
            paths.addAll(Arrays.asList(
                    "taxon.descriptions",
                    "taxon.descriptions.elements",
                    "taxon.descriptions.elements.area",
                    "taxon.descriptions.elements.status"));
        }
        return paths;
    }

    /**
     * Resolves optional area/status term trees into UUID sets used while aggregating
     * distributions. Clears previous filters when the corresponding tree UUID is unset.
     */
    private void resolveDistributionTermFilters(ChecklistExportConfigurator config) {
        config.setAllowedDistributionAreaUuids(loadTermUuids(config.getAreaTree()));
        config.setAllowedDistributionStatusUuids(loadTermUuids(config.getStatusTree()));
    }

    private Set<UUID> loadTermUuids(UUID treeUuid) {
        if (treeUuid == null || termTreeDao == null) {
            return null;
        }
        TermTree<?> tree = termTreeDao.load(treeUuid);
        if (tree == null) {
            return new HashSet<>();
        }
        List<TermDto> terms = termTreeDao.getListOfChildren(tree);
        if (terms == null || terms.isEmpty()) {
            return new HashSet<>();
        }
        return terms.stream()
                .filter(term -> term != null && term.getUuid() != null)
                .map(TermDto::getUuid)
                .collect(Collectors.toCollection(HashSet::new));
    }

    private static void applyFamily(String family, ChecklistRow accepted,
            List<ChecklistRow> synonymRows, List<ChecklistRow> relatedRows) {
        String value = family == null ? "" : family;
        accepted.setFamily(value);
        for (ChecklistRow row : synonymRows) {
            row.setFamily(value);
        }
        for (ChecklistRow row : relatedRows) {
            row.setFamily(value);
        }
    }

    private static void applyGenus(String genus, ChecklistRow accepted,
            List<ChecklistRow> synonymRows, List<ChecklistRow> relatedRows) {
        String value = genus == null ? "" : genus;
        accepted.setGenus(value);
        for (ChecklistRow row : synonymRows) {
            row.setGenus(value);
        }
        for (ChecklistRow row : relatedRows) {
            row.setGenus(value);
        }
    }

    /**
     * Warns when the classification genus differs from {@code genusOrUninomial} of the
     * accepted taxon's name (ranks at or below genus only).
     */
    static void warnIfGenusMismatch(ChecklistExportState state, TaxonNode node, String treeGenus) {
        if (treeGenus == null || treeGenus.isBlank()) {
            return;
        }
        TaxonName name = ChecklistExportState.nameOf(node);
        if (name == null) {
            return;
        }
        Rank rank = name.getRank();
        if (rank != null && rank.isHigher(Rank.GENUS())) {
            return;
        }
        String nameGenus = name.getGenusOrUninomial();
        if (nameGenus == null || nameGenus.isBlank()) {
            return;
        }
        if (treeGenus.trim().equalsIgnoreCase(nameGenus.trim())) {
            return;
        }
        String label = name.getTitleCache() != null ? name.getTitleCache() : String.valueOf(node.getUuid());
        state.getResult().addWarning("Genus mismatch for '" + label + "': tree='" + treeGenus.trim()
                + "', name.genusOrUninomial='" + nameGenus.trim() + "' (uuid=" + node.getUuid() + ")");
    }

    @Override
    protected boolean doCheck(ChecklistExportState state) {
        return false;
    }

    @Override
    protected boolean isIgnore(ChecklistExportState state) {
        return false;
    }
}
