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
import java.util.List;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import eu.etaxonomy.cdm.common.monitor.IProgressMonitor;
import eu.etaxonomy.cdm.io.common.TaxonNodeOutStreamPartitioner;
import eu.etaxonomy.cdm.io.out.TaxonNodeFilterExportBase;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;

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

    public ChecklistClassificationExport() {
        this.ioName = this.getClass().getSimpleName();
    }

    @Override
    @Transactional(readOnly = true)
    protected void doInvoke(ChecklistExportState state) {
        IProgressMonitor monitor = state.getCurrentIoProgressMonitor();
        monitor.beginTask("Checklist Export", TICKS_TOTAL);
        ChecklistExportConfigurator config = state.getConfig();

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
        if (config.isIncludeDistributions()) {
            paths.addAll(Arrays.asList(
                    "taxon.descriptions",
                    "taxon.descriptions.elements",
                    "taxon.descriptions.elements.area",
                    "taxon.descriptions.elements.status"));
        }
        return paths;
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

    @Override
    protected boolean doCheck(ChecklistExportState state) {
        return false;
    }

    @Override
    protected boolean isIgnore(ChecklistExportState state) {
        return false;
    }
}
