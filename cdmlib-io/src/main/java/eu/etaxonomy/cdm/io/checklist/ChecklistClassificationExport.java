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
import java.util.Collections;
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
import eu.etaxonomy.cdm.filter.TaxonNodeFilter;
import eu.etaxonomy.cdm.io.common.ExportResult.ExportResultState;
import eu.etaxonomy.cdm.io.common.ExportTempFileStore;
import eu.etaxonomy.cdm.io.common.IExportTempFileStore;
import eu.etaxonomy.cdm.io.common.TaxonNodeOutStreamPartitioner;
import eu.etaxonomy.cdm.io.out.TaxonNodeFilterExportBase;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.model.term.DefinedTermBase;
import eu.etaxonomy.cdm.model.term.TermNode;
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

    /** Work units reserved for writing the final export payload after streaming taxa. */
    private static final int TICKS_WRITE = 1;

    /** Share of total progress reserved for evaluating the taxon node filter (count + id list). */
    private static final int FILTER_PERCENT = 5;

    @Autowired
    private ChecklistRowFactory rowFactory;

    @Autowired
    private ITermTreeDao termTreeDao;

    @Autowired(required = false)
    private IExportTempFileStore exportTempFileStore;

    public ChecklistClassificationExport() {
        this.ioName = this.getClass().getSimpleName();
    }

    /**
     * Progress: filter evaluation ({@value #FILTER_PERCENT}%), taxon streaming, then write.
     */
    @Override
    public long countSteps(ChecklistExportState state) {
        IProgressMonitor monitor = state.getConfig().getProgressMonitor();
        if (monitor != null) {
            monitor.subTask("Counting matching taxa");
        }
        int taxonTicks = Math.max(countMatchingTaxa(state), 1);
        return filterTicksFor(taxonTicks) + taxonTicks + TICKS_WRITE;
    }

    private int countMatchingTaxa(ChecklistExportState state) {
        TaxonNodeFilter filter = state.getConfig().getTaxonNodeFilter();
        return ((Long) getTaxonNodeService().count(filter)).intValue();
    }

    /**
     * {@value #FILTER_PERCENT}% of (filter + taxa), so filter / (filter + taxa) ≈ that share.
     */
    private static int filterTicksFor(int taxonTicks) {
        return Math.max(1, (int) Math.round(taxonTicks * FILTER_PERCENT / (100.0 - FILTER_PERCENT)));
    }

    @Override
    @Transactional(readOnly = true)
    protected void doInvoke(ChecklistExportState state) {
        IProgressMonitor monitor = state.getCurrentIoProgressMonitor();
        ChecklistExportConfigurator config = state.getConfig();
        monitor.subTask("Counting matching taxa");
        int taxonTicks = Math.max(countMatchingTaxa(state), 1);
        int filterTicks = filterTicksFor(taxonTicks);
        monitor.beginTask("Checklist Export", filterTicks + taxonTicks + TICKS_WRITE);
        monitor.subTask("Resolving distribution filters");

        TaxonNodeOutStreamPartitioner<ChecklistExportState> partitioner = null;
        try {
            resolveDistributionTermFilters(config);

            partitioner = TaxonNodeOutStreamPartitioner.NewInstance(
                    this, state, config.getTaxonNodeFilter(),
                    100, monitor, taxonTicks, propertyPaths(config));

            monitor.subTask("Evaluating taxon node filter");
            partitioner.initialize();
            monitor.worked(filterTicks);

            monitor.subTask("Opening export writer");
            state.setTempFileStore(exportTempFileStore != null
                    ? exportTempFileStore
                    : ExportTempFileStore.getShared());
            state.openSink();

            monitor.subTask("Reading taxa");
            TaxonNode node = nextNode(partitioner, state, monitor, 0);
            int nodesProcessed = 0;
            String lastProgressSubTask = null;
            while (node != null) {
                if (monitor.isCanceled()) {
                    state.getResult().setState(ExportResultState.CANCELED);
                    logger.info("Checklist export cancelled after {} nodes", nodesProcessed);
                    break;
                }
                nodesProcessed++;
                try {
                    lastProgressSubTask = updateProgressSubTask(monitor, state, node, lastProgressSubTask);
                    handleNode(node, state, config);
                } catch (Exception e) {
                    reportNodeError(state, monitor, node, e);
                }
                node = nextNode(partitioner, state, monitor, nodesProcessed);
            }
            if (state.getResult().getState() != ExportResultState.CANCELED) {
                logger.info("Processed {} taxon nodes for checklist export", nodesProcessed);
            }
        } catch (Exception e) {
            reportFatal(state, monitor, e, "Unhandled error during checklist export: " + e.getMessage());
        } finally {
            closePartitionerQuietly(partitioner, state, monitor);
            try {
                state.getProcessor().createFinalResult(monitor, TICKS_WRITE);
            } catch (Exception e) {
                reportFatal(state, monitor, e, "Failed after streaming while creating export result: " + e.getMessage());
            }
            monitor.done();
        }
    }

    /**
     * Loads the next node from the stream. Partition/stream failures are fatal for further
     * streaming but still leave a partial result via {@code finally}.
     *
     * @return next node, or {@code null} at end of stream or after a fatal stream error
     */
    private static TaxonNode nextNode(TaxonNodeOutStreamPartitioner<ChecklistExportState> partitioner,
            ChecklistExportState state, IProgressMonitor monitor, int nodesProcessed) {
        try {
            return partitioner.next();
        } catch (Exception e) {
            String msg = nodesProcessed <= 0
                    ? "Failed to read taxon stream: " + e.getMessage()
                    : "Failed to load next partition after " + nodesProcessed + " nodes: " + e.getMessage();
            reportFatal(state, monitor, e, msg);
            return null;
        }
    }

    private static void reportNodeError(ChecklistExportState state, IProgressMonitor monitor,
            TaxonNode node, Exception e) {
        String label = nodeLabel(node);
        String msg = "Error exporting taxon node " + label + ": " + e.getMessage();
        state.getResult().addException(e, msg);
        if (monitor != null) {
            monitor.warning(msg, e);
        }
        logger.error(msg, e);
    }

    private static void reportFatal(ChecklistExportState state, IProgressMonitor monitor,
            Exception e, String msg) {
        state.getResult().addException(e, msg);
        if (monitor != null) {
            monitor.warning(msg, e);
        }
        logger.error(msg, e);
    }

    private static void closePartitionerQuietly(
            TaxonNodeOutStreamPartitioner<ChecklistExportState> partitioner,
            ChecklistExportState state, IProgressMonitor monitor) {
        if (partitioner == null) {
            return;
        }
        try {
            partitioner.close();
        } catch (Exception e) {
            reportFatal(state, monitor, e, "Error closing taxon stream: " + e.getMessage());
        }
    }

    private static String nodeLabel(TaxonNode node) {
        if (node == null) {
            return "(null)";
        }
        TaxonName name = ChecklistExportState.nameOf(node);
        if (name != null && name.getTitleCache() != null && !name.getTitleCache().isBlank()) {
            return "'" + name.getTitleCache() + "' (uuid=" + node.getUuid() + ")";
        }
        return String.valueOf(node.getUuid());
    }

    private void handleNode(TaxonNode node, ChecklistExportState state, ChecklistExportConfigurator config)
            throws Exception {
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
            // Already resolved in updateProgressSubTask for the progress monitor.
            String treeGenus = state.getCurrentGenusName();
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
        } else { // BELOW_TAXON
            state.addAccepted(accepted);
            for (ChecklistRow syn : synonymRows) {
                state.addAccepted(syn);
            }
            for (ChecklistRow related : withSynonymLayoutRelated) {
                state.addAccepted(related);
            }
        }

        for (ChecklistRow related : separateRelated) {
            state.addRelatedName(related);
        }

        List<ChecklistRow> distributionRows = List.of();
        if (config.isIncludeDistributions()) {
            distributionRows = rowFactory.createDistributionRows(taxon, config);
            state.addDistributions(distributionRows);
        }

        if (config.isIncludeStatistics()) {
            recordStatistics(state, accepted, synonymRows, relatedRows, distributionRows);
        }
    }

    private static void recordStatistics(ChecklistExportState state, ChecklistRow accepted,
            List<ChecklistRow> synonymRows, List<ChecklistRow> relatedRows,
            List<ChecklistRow> distributionRows) {
        ChecklistStatisticsCollector collector = state.getStatisticsCollector();
        if (collector == null) {
            return;
        }
        collector.recordAccepted(accepted, distributionRows);
        if (synonymRows != null) {
            for (ChecklistRow syn : synonymRows) {
                collector.recordSynonym(syn);
            }
        }
        if (relatedRows != null) {
            for (ChecklistRow related : relatedRows) {
                collector.recordRelated(related);
            }
        }
    }

    private static List<String> propertyPaths(ChecklistExportConfigurator config) {
        List<String> paths = new ArrayList<>(Arrays.asList("taxon", "taxon.name"));
        if (config.isDoSynonyms()) {
            paths.addAll(Arrays.asList(
                    "taxon.synonyms",
                    "taxon.synonyms.name"));
        }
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
     * Resolves optional area/status filters into UUID sets used while aggregating
     * distributions.
     */
    private void resolveDistributionTermFilters(ChecklistExportConfigurator config) {
        config.setAllowedDistributionAreaUuids(resolveAllowedDistributionAreas(config));
        config.setAllowedDistributionStatusUuids(loadTermUuids(config.getStatusTree()));
    }

    private Set<UUID> resolveAllowedDistributionAreas(ChecklistExportConfigurator config) {
        if (!config.hasSingleAreaFilter()) {
            return loadTermUuids(config.getAreaTree());
        }
        UUID geoAreaUuid = config.getSingleAreaFilterUuid();
        ChecklistDistributionAreaFilterMode mode = config.getDistributionAreaFilterMode();
        if (mode == null) {
            mode = ChecklistDistributionAreaFilterMode.EXACT_GEO_AREA;
        }
        switch (mode) {
            case NONE:
                return null;
            case AREA_TREE:
                return loadTermUuids(config.getAreaTree());
            case GEO_AREA_AND_SUBAREAS:
                return loadAreaAndDescendantUuids(config.getAreaTree(), geoAreaUuid);
            case EXACT_GEO_AREA:
            default:
                return geoAreaUuid == null ? new HashSet<>()
                        : new HashSet<>(Collections.singleton(geoAreaUuid));
        }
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

    /**
     * Geo-filter area plus all descendant areas under that area in the given term tree.
     * If the tree is missing or the area is not found, falls back to the area alone.
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private Set<UUID> loadAreaAndDescendantUuids(UUID treeUuid, UUID areaUuid) {
        Set<UUID> result = new HashSet<>();
        if (areaUuid != null) {
            result.add(areaUuid);
        }
        if (areaUuid == null || treeUuid == null || termTreeDao == null) {
            return result;
        }
        TermTree tree = termTreeDao.load(treeUuid);
        if (tree == null || tree.getRoot() == null) {
            return result;
        }
        TermNode node = findNodeByTermUuid(tree.getRoot(), areaUuid);
        if (node == null) {
            return result;
        }
        Set<DefinedTermBase> terms = new HashSet<>();
        node.getDistinctTermsRecursive(terms);
        for (DefinedTermBase term : terms) {
            if (term != null && term.getUuid() != null) {
                result.add(term.getUuid());
            }
        }
        return result;
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static TermNode findNodeByTermUuid(TermNode node, UUID termUuid) {
        if (node == null || termUuid == null) {
            return null;
        }
        DefinedTermBase term = node.getTerm();
        if (term != null && termUuid.equals(term.getUuid())) {
            return node;
        }
        for (Object childObj : node.getChildNodes()) {
            TermNode found = findNodeByTermUuid((TermNode) childObj, termUuid);
            if (found != null) {
                return found;
            }
        }
        return null;
    }

    /**
     * {@code true} when {@code areaUuid} has at least one child in the given area tree.
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    public static boolean areaHasSubareasInTree(TermTree tree, UUID areaUuid) {
        if (tree == null || tree.getRoot() == null || areaUuid == null) {
            return false;
        }
        TermNode node = findNodeByTermUuid(tree.getRoot(), areaUuid);
        return node != null && node.getChildNodes() != null && !node.getChildNodes().isEmpty();
    }

    /**
     * Updates the progress subtask when the displayed name changes: taxon's own name for
     * ranks above genus, otherwise the current genus (so the first taxon already updates status).
     *
     * @return the label last used for the subtask (possibly unchanged)
     */
    private static String updateProgressSubTask(IProgressMonitor monitor, ChecklistExportState state,
            TaxonNode node, String lastSubTask) {
        String label = progressLabelFor(state, node);
        if (label != null && !label.isBlank() && !label.equals(lastSubTask)) {
            monitor.subTask(label);
            return label;
        }
        return lastSubTask;
    }

    /**
     * Label for the progress subtask; always keeps {@link ChecklistExportState#resolveGenus}
     * in sync for later genus columns.
     */
    private static String progressLabelFor(ChecklistExportState state, TaxonNode node) {
        TaxonName name = ChecklistExportState.nameOf(node);
        Rank rank = name == null ? null : name.getRank();
        String genus = state.resolveGenus(node);
        if (rank != null && rank.isHigher(Rank.GENUS())) {
            return progressNameLabel(name);
        }
        return genus;
    }

    private static String progressNameLabel(TaxonName name) {
        if (name == null) {
            return null;
        }
        if (name.getNameCache() != null && !name.getNameCache().isBlank()) {
            return name.getNameCache();
        }
        if (name.getGenusOrUninomial() != null && !name.getGenusOrUninomial().isBlank()) {
            return name.getGenusOrUninomial();
        }
        return name.getTitleCache();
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
