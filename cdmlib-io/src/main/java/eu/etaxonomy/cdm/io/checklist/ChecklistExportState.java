/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.util.List;

import eu.etaxonomy.cdm.hibernate.HibernateProxyHelper;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportTempFileStore;
import eu.etaxonomy.cdm.io.common.IExportTempFileStore;
import eu.etaxonomy.cdm.io.out.TaxonNodeFilterExportStateBase;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;

/**
 * State for {@link ChecklistClassificationExport}.
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistExportState
        extends TaxonNodeFilterExportStateBase<ChecklistExportConfigurator, ChecklistExportState> {

    private final ChecklistExportResultProcessor processor;

    private ChecklistExportSink sink;
    private ChecklistStatisticsCollector statisticsCollector;
    private IExportTempFileStore tempFileStore = ExportTempFileStore.getShared();

    /**
     * Family name remembered while walking the classification in tree / rank order.
     * Cleared when a taxon with rank higher than family is encountered.
     */
    private String currentFamilyName;

    /**
     * Genus name remembered while walking the classification in tree / rank order.
     * Cleared when a taxon with rank higher than genus is encountered.
     */
    private String currentGenusName;

    public ChecklistExportState(ChecklistExportConfigurator config) {
        super(config);
        setResult(ExportResult.NewInstance(config.getResultType()));
        this.processor = new ChecklistExportResultProcessor(this);
    }

    public ChecklistExportResultProcessor getProcessor() {
        return processor;
    }

    public void setTempFileStore(IExportTempFileStore tempFileStore) {
        if (tempFileStore != null) {
            this.tempFileStore = tempFileStore;
        }
    }

    public void openSink() throws Exception {
        if (sink != null) {
            sink.close();
        }
        sink = ChecklistExportSink.open(getConfig(), tempFileStore);
        if (getConfig().isIncludeStatistics()) {
            statisticsCollector = new ChecklistStatisticsCollector(
                    getConfig().isStatisticsByDistributionStatusEffective());
        } else {
            statisticsCollector = null;
        }
    }

    ChecklistExportSink getSink() {
        return sink;
    }

    public ChecklistStatisticsCollector getStatisticsCollector() {
        return statisticsCollector;
    }

    /**
     * Writes collected statistics to the sink when statistics were requested.
     */
    public void writeStatisticsIfNeeded() throws Exception {
        if (sink == null || !getConfig().isIncludeStatistics()) {
            return;
        }
        if (statisticsCollector == null) {
            statisticsCollector = new ChecklistStatisticsCollector(
                    getConfig().isStatisticsByDistributionStatusEffective());
        }
        sink.writeStatistics(statisticsCollector.toSheet());
    }

    public void addAccepted(ChecklistRow row) throws Exception {
        write(acceptedTable(), row);
    }

    public void addSynonym(ChecklistRow row) throws Exception {
        write(ChecklistTable.SYNONYMS, row);
    }

    public void addRelatedName(ChecklistRow row) throws Exception {
        write(ChecklistTable.RELATED_NAMES, row);
    }

    public void addDistribution(ChecklistRow row) throws Exception {
        write(ChecklistTable.DISTRIBUTIONS, row);
    }

    public void addDistributions(List<ChecklistRow> rows) throws Exception {
        if (rows == null) {
            return;
        }
        for (ChecklistRow row : rows) {
            addDistribution(row);
        }
    }

    private ChecklistTable acceptedTable() {
        return getConfig().needsSynonymTable() ? ChecklistTable.TAXA : ChecklistTable.CHECKLIST;
    }

    private void write(ChecklistTable table, ChecklistRow row) throws Exception {
        if (row == null) {
            return;
        }
        if (sink == null) {
            throw new IllegalStateException("Checklist export sink is not open");
        }
        sink.write(table, row);
    }

    /**
     * Updates the remembered family for tree-ordered traversal and returns the family
     * value for the given node (empty for ranks higher than family).
     * <p>
     * When the stream has not yet seen a family node (e.g. subtree export), falls back
     * to {@link TaxonNode#getAncestorOfRank(Rank)}.
     */
    public String resolveFamily(TaxonNode node) {
        Rank rank = rankOf(node);
        if (rank != null) {
            if (rank.isHigher(Rank.FAMILY())) {
                currentFamilyName = null;
                return null;
            }
            if (rank.equals(Rank.FAMILY())) {
                currentFamilyName = rankLabelOf(node);
                return currentFamilyName;
            }
        }
        if (currentFamilyName == null) {
            TaxonNode familyNode = node == null ? null : node.getAncestorOfRank(Rank.FAMILY());
            currentFamilyName = rankLabelOf(familyNode);
        }
        return currentFamilyName;
    }

    /**
     * Updates the remembered genus for tree-ordered traversal and returns the genus
     * value for the given node ({@code null} for ranks higher than genus).
     * <p>
     * When the stream has not yet seen a genus node (e.g. subtree export), falls back
     * to {@link TaxonNode#getAncestorOfRank(Rank)}.
     */
    public String resolveGenus(TaxonNode node) {
        Rank rank = rankOf(node);
        if (rank != null) {
            if (rank.isHigher(Rank.GENUS())) {
                currentGenusName = null;
                return null;
            }
            if (rank.equals(Rank.GENUS())) {
                currentGenusName = rankLabelOf(node);
                return currentGenusName;
            }
        }
        if (currentGenusName == null) {
            TaxonNode genusNode = node == null ? null : node.getAncestorOfRank(Rank.GENUS());
            currentGenusName = rankLabelOf(genusNode);
        }
        return currentGenusName;
    }

    String getCurrentFamilyName() {
        return currentFamilyName;
    }

    String getCurrentGenusName() {
        return currentGenusName;
    }

    private static Rank rankOf(TaxonNode node) {
        TaxonName name = nameOf(node);
        return name == null ? null : name.getRank();
    }

    private static String rankLabelOf(TaxonNode node) {
        TaxonName name = nameOf(node);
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

    static TaxonName nameOf(TaxonNode node) {
        if (node == null) {
            return null;
        }
        Taxon taxon = HibernateProxyHelper.deproxy(node.getTaxon(), Taxon.class);
        if (taxon == null) {
            return null;
        }
        return HibernateProxyHelper.deproxy(taxon.getName(), TaxonName.class);
    }
}
