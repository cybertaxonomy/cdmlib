/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.util.Set;
import java.util.UUID;

import eu.etaxonomy.cdm.database.ICdmDataSource;
import eu.etaxonomy.cdm.filter.TaxonNodeFilter.TaxonNodeFilterSortMode;
import eu.etaxonomy.cdm.io.common.CsvIOConfigurator;
import eu.etaxonomy.cdm.io.common.ExportResultType;
import eu.etaxonomy.cdm.io.common.mapping.out.IExportTransformer;
import eu.etaxonomy.cdm.io.out.TaxonNodeFilterExportConfiguratorBase;

/**
 * Configuration for {@link ChecklistClassificationExport}.
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistExportConfigurator
        extends TaxonNodeFilterExportConfiguratorBase<ChecklistExportState, ChecklistExportConfigurator> {

    private static final long serialVersionUID = -4182917741055221841L;

    private ChecklistOutputFormat outputFormat = ChecklistOutputFormat.XLSX;
    private ChecklistSynonymLayout synonymLayout = ChecklistSynonymLayout.SEPARATE_TABLE;
    private ChecklistRelatedNameTableMode relatedNameTableMode = ChecklistRelatedNameTableMode.WITH_SYNONYMS;

    private boolean includeTaxonUuid = true;
    private boolean includeFullName = true;
    private boolean includeNameCache = false;
    private boolean includeAuthorship = false;
    private boolean includeNameWithReference = false;
    private boolean includeNameUuid = false;
    private boolean includeTaxonSecReference = false;
    /**
     * When exactly one area is in the taxon node area filter, optionally add a taxon-table
     * column with the aggregated presence/absence status for that area.
     */
    private boolean includeFilteredAreaStatus = false;
    private String filteredAreaLabel;
    private boolean includeMisappliedNames = false;
    private boolean includeProParteSynonyms = false;
    /**
     * When synonyms or related names are exported ({@link #needsRecordTypeColumn()}),
     * optionally add the accepted taxon's name next to {@code AcceptedTaxonUUID}.
     */
    private boolean includeAcceptedTaxonName = false;
    private boolean includeRevisionStatus = false;
    private boolean includeTaxonStatus = true;
    private boolean includePlacementStatus = false;
    private boolean includeNomenclaturalReference = false;
    private boolean includeNomenclaturalStatus = false;
    private boolean includeHybridInfo = false;
    private boolean includeFamily = true;
    private boolean includeGenus = true;
    private boolean includeRank = true;
    private boolean includeTreeIndex = false;
    private boolean includeDistributions = false;
    /**
     * Optional statistics sheet/table in Print Publication by-rank layout
     * (ranks as rows, entity kinds as columns).
     */
    private boolean includeStatistics = false;
    /**
     * When {@link #includeStatistics} and {@link #includeDistributions} are both on,
     * split accepted-taxon counts by distribution status as a third dimension.
     */
    private boolean statisticsByDistributionStatus = false;
    /** When distributions are exported, include computed/aggregated distribution descriptions (default {@code true}). */
    private boolean includeComputedDistributions = true;
    /** When distributions are exported, also include unpublished distribution descriptions (default {@code false}). */
    private boolean includeUnpublishedDistributions = false;
    /**
     * Optional column flagging unpublished taxa ({@code 1}/{@code 0}). Only effective when
     * {@link eu.etaxonomy.cdm.filter.TaxonNodeFilter#isIncludeUnpublished()} is {@code true}.
     */
    private boolean includeUnpublished = false;
    /**
     * When a single geo-filter area is set, controls how that filter applies to the
     * distributions table. Ignored when no geo filter is present.
     */
    private ChecklistDistributionAreaFilterMode distributionAreaFilterMode =
            ChecklistDistributionAreaFilterMode.EXACT_GEO_AREA;
    /**
     * Optional {@code TermTree<NamedArea>}: used without a geo filter as an area allow-list,
     * with {@link ChecklistDistributionAreaFilterMode#AREA_TREE}, and with
     * {@link ChecklistDistributionAreaFilterMode#GEO_AREA_AND_SUBAREAS} to define the
     * area hierarchy for sub-area expansion ({@code null} = no tree).
     */
    private UUID areaTree;
    /**
     * Optional {@code TermTree<PresenceAbsenceTerm>}: only statuses contained in this tree
     * are considered when aggregating distribution status ({@code null} = no status filter).
     */
    private UUID statusTree;
    /**
     * Resolved area UUIDs from {@link #areaTree} for the current export run.
     * {@code null} means unrestricted; empty means no area matches.
     */
    private transient Set<UUID> allowedDistributionAreaUuids;
    /**
     * Resolved status UUIDs from {@link #statusTree} for the current export run.
     * {@code null} means unrestricted; empty means no status matches.
     */
    private transient Set<UUID> allowedDistributionStatusUuids;
    private boolean includeHeaderLines = true;

    /**
     * When CSV is combined with at least one extra table, wrap the CSV files in a ZIP
     * archive (default {@code true}).
     */
    private boolean createZipFile = true;

    private CsvIOConfigurator csvConfig = CsvIOConfigurator.NewInstance();

    public static ChecklistExportConfigurator NewInstance() {
        return new ChecklistExportConfigurator(null);
    }

    public static ChecklistExportConfigurator NewInstance(ICdmDataSource source) {
        ChecklistExportConfigurator result = new ChecklistExportConfigurator(null);
        result.setSource(source);
        return result;
    }

    private ChecklistExportConfigurator(IExportTransformer transformer) {
        super(transformer);
        setDoSynonyms(false);
        setUserFriendlyIOName("Checklist Export");
        setTarget(TARGET.EXPORT_DATA);
        setSortMode(TaxonNodeFilterSortMode.ALPHABETIC_WITH_RANK);
        csvConfig.setEncoding("UTF-8");
        csvConfig.setIncludeHeaderLines(true);
        refreshResultType();
    }

    @Override
    public ChecklistExportState getNewState() {
        refreshResultType();
        return new ChecklistExportState(this);
    }

    @Override
    @SuppressWarnings("unchecked")
    protected void makeIoClassList() {
        ioClassList = new Class[] { ChecklistClassificationExport.class };
    }

    @Override
    public String getDestinationNameString() {
        if (getDestination() != null) {
            return getDestination().getName();
        }
        return null;
    }

    /**
     * Adapts {@link #getResultType()} to the current format / multi-table / ZIP settings.
     */
    public void refreshResultType() {
        // All checklist formats use server temp files + download token.
        this.resultType = ExportResultType.FILE_HANDLE;
    }

    public boolean hasMultipleCsvFiles() {
        return outputFormat == ChecklistOutputFormat.CSV && hasMultipleTables();
    }

    public boolean hasMultipleTables() {
        return needsSynonymTable() || needsRelatedNameTable() || needsDistributionTable()
                || needsStatisticsTable();
    }

    public boolean needsDistributionTable() {
        return includeDistributions;
    }

    public boolean needsStatisticsTable() {
        return includeStatistics;
    }

    /**
     * {@code true} when statistics should be split by distribution status
     * (requires both statistics and distributions).
     */
    public boolean isStatisticsByDistributionStatusEffective() {
        return includeStatistics && includeDistributions && statisticsByDistributionStatus;
    }

    public boolean needsSynonymTable() {
        if (synonymLayout != ChecklistSynonymLayout.SEPARATE_TABLE) {
            return false;
        }
        // Related names may follow the synonym layout even when ordinary synonyms are off.
        return isDoSynonyms() || relatedNamesFollowSynonymLayout();
    }

    public boolean needsRelatedNameTable() {
        return exportsRelatedNames()
                && relatedNameTableMode == ChecklistRelatedNameTableMode.SEPARATE_TABLE;
    }

    public boolean exportsRelatedNames() {
        return includeMisappliedNames || includeProParteSynonyms;
    }

    public boolean needsRecordTypeColumn() {
        return isDoSynonyms() || exportsRelatedNames();
    }

    public boolean relatedNamesFollowSynonymLayout() {
        return exportsRelatedNames()
                && relatedNameTableMode == ChecklistRelatedNameTableMode.WITH_SYNONYMS;
    }

    // --- getters / setters ---

    public ChecklistOutputFormat getOutputFormat() {
        return outputFormat;
    }

    public void setOutputFormat(ChecklistOutputFormat outputFormat) {
        this.outputFormat = outputFormat == null ? ChecklistOutputFormat.XLSX : outputFormat;
        refreshResultType();
    }

    public ChecklistSynonymLayout getSynonymLayout() {
        return synonymLayout;
    }

    public void setSynonymLayout(ChecklistSynonymLayout synonymLayout) {
        this.synonymLayout = synonymLayout == null ? ChecklistSynonymLayout.SEPARATE_TABLE : synonymLayout;
        refreshResultType();
    }

    public ChecklistRelatedNameTableMode getRelatedNameTableMode() {
        return relatedNameTableMode;
    }

    public void setRelatedNameTableMode(ChecklistRelatedNameTableMode relatedNameTableMode) {
        this.relatedNameTableMode = relatedNameTableMode == null
                ? ChecklistRelatedNameTableMode.WITH_SYNONYMS
                : relatedNameTableMode;
        refreshResultType();
    }

    public boolean isIncludeTaxonUuid() {
        return includeTaxonUuid;
    }

    public void setIncludeTaxonUuid(boolean includeTaxonUuid) {
        this.includeTaxonUuid = includeTaxonUuid;
    }

    public boolean isIncludeFullName() {
        return includeFullName;
    }

    public void setIncludeFullName(boolean includeFullName) {
        this.includeFullName = includeFullName;
    }

    public boolean isIncludeNameCache() {
        return includeNameCache;
    }

    public void setIncludeNameCache(boolean includeNameCache) {
        this.includeNameCache = includeNameCache;
    }

    public boolean isIncludeAuthorship() {
        return includeAuthorship;
    }

    public void setIncludeAuthorship(boolean includeAuthorship) {
        this.includeAuthorship = includeAuthorship;
    }

    public boolean isIncludeNameWithReference() {
        return includeNameWithReference;
    }

    public void setIncludeNameWithReference(boolean includeNameWithReference) {
        this.includeNameWithReference = includeNameWithReference;
    }

    public boolean isIncludeNameUuid() {
        return includeNameUuid;
    }

    public void setIncludeNameUuid(boolean includeNameUuid) {
        this.includeNameUuid = includeNameUuid;
    }

    public boolean isIncludeTaxonSecReference() {
        return includeTaxonSecReference;
    }

    public void setIncludeTaxonSecReference(boolean includeTaxonSecReference) {
        this.includeTaxonSecReference = includeTaxonSecReference;
    }

    public boolean isIncludeFilteredAreaStatus() {
        return includeFilteredAreaStatus && hasSingleAreaFilter();
    }

    public void setIncludeFilteredAreaStatus(boolean includeFilteredAreaStatus) {
        this.includeFilteredAreaStatus = includeFilteredAreaStatus;
    }

    public String getFilteredAreaLabel() {
        return filteredAreaLabel;
    }

    public void setFilteredAreaLabel(String filteredAreaLabel) {
        this.filteredAreaLabel = filteredAreaLabel;
    }

    public boolean hasSingleAreaFilter() {
        return getTaxonNodeFilter() != null
                && getTaxonNodeFilter().getAreaFilter() != null
                && getTaxonNodeFilter().getAreaFilter().size() == 1;
    }

    public java.util.UUID getSingleAreaFilterUuid() {
        if (!hasSingleAreaFilter()) {
            return null;
        }
        return getTaxonNodeFilter().getAreaFilter().get(0).getUuid();
    }

    public String getFilteredAreaStatusHeader() {
        if (filteredAreaLabel != null && !filteredAreaLabel.isBlank()) {
            return "Status (" + filteredAreaLabel + ")";
        }
        return "AreaStatus";
    }

    public boolean needsDistributionData() {
        return isIncludeDistributions() || isIncludeFilteredAreaStatus();
    }

    /**
     * {@code true} if at least one of TaxonUUID, Fullname, NameCache or NameUUID is selected.
     */
    public boolean hasNameIdentityColumn() {
        return includeTaxonUuid || includeFullName || includeNameCache || includeNameUuid;
    }

    public boolean isIncludeMisappliedNames() {
        return includeMisappliedNames;
    }

    public void setIncludeMisappliedNames(boolean includeMisappliedNames) {
        this.includeMisappliedNames = includeMisappliedNames;
        refreshResultType();
    }

    public boolean isIncludeProParteSynonyms() {
        return includeProParteSynonyms;
    }

    public void setIncludeProParteSynonyms(boolean includeProParteSynonyms) {
        this.includeProParteSynonyms = includeProParteSynonyms;
        refreshResultType();
    }

    public boolean isIncludeAcceptedTaxonName() {
        return includeAcceptedTaxonName && needsRecordTypeColumn();
    }

    public void setIncludeAcceptedTaxonName(boolean includeAcceptedTaxonName) {
        this.includeAcceptedTaxonName = includeAcceptedTaxonName;
    }

    public boolean isIncludeRevisionStatus() {
        return includeRevisionStatus;
    }

    public void setIncludeRevisionStatus(boolean includeRevisionStatus) {
        this.includeRevisionStatus = includeRevisionStatus;
    }

    public boolean isIncludeTaxonStatus() {
        return includeTaxonStatus;
    }

    public void setIncludeTaxonStatus(boolean includeTaxonStatus) {
        this.includeTaxonStatus = includeTaxonStatus;
    }

    public boolean isIncludePlacementStatus() {
        return includePlacementStatus;
    }

    public void setIncludePlacementStatus(boolean includePlacementStatus) {
        this.includePlacementStatus = includePlacementStatus;
    }

    public boolean isIncludeNomenclaturalReference() {
        return includeNomenclaturalReference;
    }

    public void setIncludeNomenclaturalReference(boolean includeNomenclaturalReference) {
        this.includeNomenclaturalReference = includeNomenclaturalReference;
    }

    public boolean isIncludeNomenclaturalStatus() {
        return includeNomenclaturalStatus;
    }

    public void setIncludeNomenclaturalStatus(boolean includeNomenclaturalStatus) {
        this.includeNomenclaturalStatus = includeNomenclaturalStatus;
    }

    public boolean isIncludeHybridInfo() {
        return includeHybridInfo;
    }

    public void setIncludeHybridInfo(boolean includeHybridInfo) {
        this.includeHybridInfo = includeHybridInfo;
    }

    public boolean isIncludeFamily() {
        return includeFamily;
    }

    public void setIncludeFamily(boolean includeFamily) {
        this.includeFamily = includeFamily;
    }

    public boolean isIncludeGenus() {
        return includeGenus;
    }

    public void setIncludeGenus(boolean includeGenus) {
        this.includeGenus = includeGenus;
    }

    public boolean isIncludeRank() {
        return includeRank;
    }

    public void setIncludeRank(boolean includeRank) {
        this.includeRank = includeRank;
    }

    public boolean isIncludeTreeIndex() {
        return includeTreeIndex;
    }

    public void setIncludeTreeIndex(boolean includeTreeIndex) {
        this.includeTreeIndex = includeTreeIndex;
    }

    public boolean isIncludeDistributions() {
        return includeDistributions;
    }

    public void setIncludeDistributions(boolean includeDistributions) {
        this.includeDistributions = includeDistributions;
        refreshResultType();
    }

    public boolean isIncludeStatistics() {
        return includeStatistics;
    }

    public void setIncludeStatistics(boolean includeStatistics) {
        this.includeStatistics = includeStatistics;
        refreshResultType();
    }

    public boolean isStatisticsByDistributionStatus() {
        return statisticsByDistributionStatus;
    }

    public void setStatisticsByDistributionStatus(boolean statisticsByDistributionStatus) {
        this.statisticsByDistributionStatus = statisticsByDistributionStatus;
    }

    public boolean isIncludeComputedDistributions() {
        return includeComputedDistributions;
    }

    public void setIncludeComputedDistributions(boolean includeComputedDistributions) {
        this.includeComputedDistributions = includeComputedDistributions;
    }

    public boolean isIncludeUnpublishedDistributions() {
        return includeUnpublishedDistributions;
    }

    public void setIncludeUnpublishedDistributions(boolean includeUnpublishedDistributions) {
        this.includeUnpublishedDistributions = includeUnpublishedDistributions;
    }

    public boolean isIncludeUnpublished() {
        return includeUnpublished
                && getTaxonNodeFilter() != null
                && getTaxonNodeFilter().isIncludeUnpublished();
    }

    public void setIncludeUnpublished(boolean includeUnpublished) {
        this.includeUnpublished = includeUnpublished;
    }

    public ChecklistDistributionAreaFilterMode getDistributionAreaFilterMode() {
        return distributionAreaFilterMode;
    }

    public void setDistributionAreaFilterMode(ChecklistDistributionAreaFilterMode distributionAreaFilterMode) {
        this.distributionAreaFilterMode = distributionAreaFilterMode == null
                ? ChecklistDistributionAreaFilterMode.EXACT_GEO_AREA
                : distributionAreaFilterMode;
    }

    public UUID getAreaTree() {
        return areaTree;
    }

    public void setAreaTree(UUID areaTree) {
        this.areaTree = areaTree;
    }

    public UUID getStatusTree() {
        return statusTree;
    }

    public void setStatusTree(UUID statusTree) {
        this.statusTree = statusTree;
    }

    public Set<UUID> getAllowedDistributionAreaUuids() {
        return allowedDistributionAreaUuids;
    }

    /**
     * Sets the resolved area filter for the export run. Pass {@code null} for no filter.
     */
    public void setAllowedDistributionAreaUuids(Set<UUID> allowedDistributionAreaUuids) {
        this.allowedDistributionAreaUuids = allowedDistributionAreaUuids;
    }

    public Set<UUID> getAllowedDistributionStatusUuids() {
        return allowedDistributionStatusUuids;
    }

    /**
     * Sets the resolved status filter for the export run. Pass {@code null} for no filter.
     */
    public void setAllowedDistributionStatusUuids(Set<UUID> allowedDistributionStatusUuids) {
        this.allowedDistributionStatusUuids = allowedDistributionStatusUuids;
    }

    public boolean isDistributionAreaAllowed(UUID areaUuid) {
        return allowedDistributionAreaUuids == null
                || (areaUuid != null && allowedDistributionAreaUuids.contains(areaUuid));
    }

    public boolean isDistributionStatusAllowed(UUID statusUuid) {
        return allowedDistributionStatusUuids == null
                || (statusUuid != null && allowedDistributionStatusUuids.contains(statusUuid));
    }

    public boolean isIncludeHeaderLines() {
        return includeHeaderLines;
    }

    public void setIncludeHeaderLines(boolean includeHeaderLines) {
        this.includeHeaderLines = includeHeaderLines;
        csvConfig.setIncludeHeaderLines(includeHeaderLines);
    }

    public boolean isCreateZipFile() {
        return createZipFile;
    }

    public void setCreateZipFile(boolean createZipFile) {
        this.createZipFile = createZipFile;
        refreshResultType();
    }

    public CsvIOConfigurator getCsvConfig() {
        return csvConfig;
    }

    public void setCsvConfig(CsvIOConfigurator csvConfig) {
        this.csvConfig = csvConfig == null ? CsvIOConfigurator.NewInstance() : csvConfig;
    }

    @Override
    public void setDoSynonyms(boolean doSynonyms) {
        super.setDoSynonyms(doSynonyms);
        refreshResultType();
    }

    public String getFieldsTerminatedBy() {
        return csvConfig.getFieldsTerminatedBy();
    }

    public String getFieldsEnclosedBy() {
        return csvConfig.getFieldsEnclosedBy();
    }

    public String getLinesTerminatedBy() {
        return csvConfig.getLinesTerminatedBy();
    }

    public String getEncoding() {
        return csvConfig.getEncoding();
    }
}
