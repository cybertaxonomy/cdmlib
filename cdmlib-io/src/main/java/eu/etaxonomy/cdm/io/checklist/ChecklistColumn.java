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
import java.util.List;
import java.util.function.Function;

/**
 * Configurable checklist columns with header labels and value extractors.
 *
 * @author muellera
 * @since 14.12.2026
 */
public enum ChecklistColumn {

    TAXON_UUID("TaxonUUID", row -> uuid(row.getTaxonUuid())),
    FULL_NAME("Fullname", ChecklistRow::getFullName),
    NAME_CACHE("NameCache", ChecklistRow::getNameCache),
    AUTHORSHIP("Authorship", ChecklistRow::getAuthorship),
    NAME_WITH_REFERENCE("NameWithReference", ChecklistRow::getNameWithReference),
    NAME_UUID("NameUUID", row -> uuid(row.getNameUuid())),
    TAXON_SEC_REFERENCE("TaxonReference", ChecklistRow::getTaxonSecReference),
    FAMILY("Family", ChecklistRow::getFamily),
    GENUS("Genus", ChecklistRow::getGenus),
    RANK("Rank", ChecklistRow::getRank),
    TREE_INDEX("TreeIndex", ChecklistRow::getTreeIndex),
    RECORD_TYPE("RecordType", row -> row.getRecordType() == null ? null : row.getRecordType().getLabel()),
    ACCEPTED_TAXON_UUID("AcceptedTaxonUUID", row -> uuid(row.getAcceptedTaxonUuid())),
    ACCEPTED_TAXON_NAME("AcceptedTaxonName", ChecklistRow::getAcceptedTaxonName),
    TAXON_STATUS("TaxonStatus", ChecklistRow::getTaxonStatus),
    PLACEMENT_STATUS("PlacementStatus", ChecklistRow::getPlacementStatus),
    PLACEMENT_STATUS_COMMENT("PlacementStatusComment", ChecklistRow::getPlacementStatusComment),
    REVISION_STATUS("RevisionStatus", ChecklistRow::getRevisionStatus),
    NOMENCLATURAL_REFERENCE("NomenclaturalReference", ChecklistRow::getNomenclaturalReference),
    NOMENCLATURAL_STATUS("NomenclaturalStatus", ChecklistRow::getNomenclaturalStatus),
    HYBRID("Hybrid", row -> bool(row.getHybrid())),
    HYBRID_FORMULA("HybridFormula", row -> bool(row.getHybridFormula())),
    HYBRID_NAME("HybridName", row -> bool(row.getHybridName())),
    UNPUBLISHED("Unpublished", row -> bool(row.getUnpublished())),
    AREA("Area", ChecklistRow::getArea),
    DISTRIBUTION_STATUS("Status", ChecklistRow::getDistributionStatus),
    FILTERED_AREA_STATUS("AreaStatus", ChecklistRow::getFilteredAreaStatus);

    private final String header;
    private final Function<ChecklistRow, String> extractor;

    private ChecklistColumn(String header, Function<ChecklistRow, String> extractor) {
        this.header = header;
        this.extractor = extractor;
    }

    public String getHeader() {
        return header;
    }

    public String valueOf(ChecklistRow row) {
        String value = extractor.apply(row);
        return value == null ? "" : value;
    }

    public static List<ChecklistColumn> activeColumns(ChecklistExportConfigurator config) {
        return activeColumns(config, null);
    }

    public static List<ChecklistColumn> activeColumns(ChecklistExportConfigurator config, ChecklistTable table) {
        if (table == ChecklistTable.DISTRIBUTIONS) {
            List<ChecklistColumn> columns = new ArrayList<>();
            columns.add(TAXON_UUID);
            columns.add(FULL_NAME);
            columns.add(AREA);
            columns.add(DISTRIBUTION_STATUS);
            return columns;
        }

        List<ChecklistColumn> columns = new ArrayList<>();
        // Identity
        if (config.isIncludeTaxonUuid()) {
            columns.add(TAXON_UUID);
        }
        if (config.isIncludeFullName()) {
            columns.add(FULL_NAME);
        }
        // Hierarchy
        if (config.isIncludeFamily()) {
            columns.add(FAMILY);
        }
        if (config.isIncludeGenus()) {
            columns.add(GENUS);
        }
        if (config.isIncludePlacementStatus()) {
            columns.add(PLACEMENT_STATUS);
            columns.add(PLACEMENT_STATUS_COMMENT);
        }
        if (config.isIncludeTreeIndex()) {
            columns.add(TREE_INDEX);
        }
        // Name
        if (config.isIncludeNameUuid()) {
            columns.add(NAME_UUID);
        }
        if (config.isIncludeRank()) {
            columns.add(RANK);
        }
        if (config.isIncludeNameCache()) {
            columns.add(NAME_CACHE);
        }
        if (config.isIncludeAuthorship()) {
            columns.add(AUTHORSHIP);
        }
        if (config.isIncludeNomenclaturalReference()) {
            columns.add(NOMENCLATURAL_REFERENCE);
        }
        if (config.isIncludeNameWithReference()) {
            columns.add(NAME_WITH_REFERENCE);
        }
        if (config.isIncludeNomenclaturalStatus()) {
            columns.add(NOMENCLATURAL_STATUS);
        }
        if (config.isIncludeHybridInfo()) {
            columns.add(HYBRID);
            columns.add(HYBRID_FORMULA);
            columns.add(HYBRID_NAME);
        }
        // Taxon
        if (config.isIncludeTaxonSecReference()) {
            columns.add(TAXON_SEC_REFERENCE);
        }
        if (config.isIncludeUnpublished()) {
            columns.add(UNPUBLISHED);
        }
        if (config.isIncludeTaxonStatus()) {
            columns.add(TAXON_STATUS);
        }
        if (config.isIncludeRevisionStatus()) {
            columns.add(REVISION_STATUS);
        }
        if (config.needsRecordTypeColumn()) {
            columns.add(RECORD_TYPE);
            // Separate taxa table holds only accepted taxa — link columns belong on
            // synonym / related-name tables (or the combined checklist table).
            if (table != ChecklistTable.TAXA) {
                columns.add(ACCEPTED_TAXON_UUID);
                if (config.isIncludeAcceptedTaxonName()) {
                    columns.add(ACCEPTED_TAXON_NAME);
                }
            }
        }
        // Distribution
        if (config.isIncludeFilteredAreaStatus()) {
            columns.add(FILTERED_AREA_STATUS);
        }
        return columns;
    }

    public static String[] headers(List<ChecklistColumn> columns) {
        return headers(columns, null);
    }

    public static String[] headers(List<ChecklistColumn> columns, ChecklistExportConfigurator config) {
        String[] headers = new String[columns.size()];
        for (int i = 0; i < columns.size(); i++) {
            ChecklistColumn column = columns.get(i);
            if (column == FILTERED_AREA_STATUS && config != null) {
                headers[i] = config.getFilteredAreaStatusHeader();
            } else {
                headers[i] = column.getHeader();
            }
        }
        return headers;
    }

    public static String[] values(List<ChecklistColumn> columns, ChecklistRow row) {
        String[] values = new String[columns.size()];
        for (int i = 0; i < columns.size(); i++) {
            values[i] = columns.get(i).valueOf(row);
        }
        return values;
    }

    private static String uuid(java.util.UUID uuid) {
        return uuid == null ? "" : uuid.toString();
    }

    private static String bool(Boolean value) {
        if (value == null) {
            return "";
        }
        return value.booleanValue() ? "1" : "0";
    }
}
