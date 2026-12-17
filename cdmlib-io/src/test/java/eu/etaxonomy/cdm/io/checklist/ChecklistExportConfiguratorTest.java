/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.filter.TaxonNodeFilter.TaxonNodeFilterSortMode;
import eu.etaxonomy.cdm.io.common.ExportResultType;

/**
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistExportConfiguratorTest {

    @Test
    public void testDefaults() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();

        assertFalse(config.isDoSynonyms());
        assertTrue(config.isIncludeTaxonUuid());
        assertTrue(config.isIncludeFullName());
        assertFalse(config.isIncludeNameCache());
        assertFalse(config.isIncludeAuthorship());
        assertFalse(config.isIncludeNameWithReference());
        assertFalse(config.isIncludeNameUuid());
        assertFalse(config.isIncludeTaxonSecReference());
        assertFalse(config.isIncludeFilteredAreaStatus());
        assertTrue(config.hasNameIdentityColumn());
        assertFalse(config.isIncludeMisappliedNames());
        assertFalse(config.isIncludeProParteSynonyms());
        assertFalse(config.isIncludeRevisionStatus());
        assertTrue(config.isIncludeTaxonStatus());
        assertFalse(config.isIncludePlacementStatus());
        assertFalse(config.isIncludeNomenclaturalReference());
        assertFalse(config.isIncludeNomenclaturalStatus());
        assertFalse(config.isIncludeHybridInfo());
        assertTrue(config.isIncludeFamily());
        assertTrue(config.isIncludeGenus());
        assertTrue(config.isIncludeRank());
        assertFalse(config.isIncludeTreeIndex());
        assertFalse(config.isIncludeDistributions());
        assertFalse(config.isIncludeStatistics());
        assertFalse(config.isStatisticsByDistributionStatus());
        assertFalse(config.isStatisticsByDistributionStatusEffective());
        assertFalse(config.needsStatisticsTable());
        assertTrue(config.isIncludeComputedDistributions());
        assertFalse(config.isIncludeUnpublishedDistributions());
        assertFalse(config.isIncludeUnpublished());
        assertEquals(ChecklistDistributionAreaFilterMode.EXACT_GEO_AREA,
                config.getDistributionAreaFilterMode());
        assertTrue(config.isIncludeHeaderLines());
        assertTrue(config.isCreateZipFile());
        assertEquals(ChecklistOutputFormat.XLSX, config.getOutputFormat());
        assertEquals(ChecklistSynonymLayout.SEPARATE_TABLE, config.getSynonymLayout());
        assertEquals(ChecklistRelatedNameTableMode.WITH_SYNONYMS, config.getRelatedNameTableMode());
        assertEquals(TaxonNodeFilterSortMode.ALPHABETIC_WITH_RANK, config.getTaxonNodeFilter().getSortMode());
        assertEquals(ExportResultType.FILE_HANDLE, config.getResultType());
        assertEquals("UTF-8", config.getEncoding());
        assertEquals(";", config.getFieldsTerminatedBy());
    }

    @Test
    public void testStatisticsFlags() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeStatistics(true);
        assertTrue(config.needsStatisticsTable());
        assertTrue(config.hasMultipleTables());
        assertFalse(config.isStatisticsByDistributionStatusEffective());

        config.setStatisticsByDistributionStatus(true);
        assertFalse(config.isStatisticsByDistributionStatusEffective());

        config.setIncludeDistributions(true);
        assertTrue(config.isStatisticsByDistributionStatusEffective());
    }

    @Test
    public void testResultTypeAlwaysFileHandle() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setOutputFormat(ChecklistOutputFormat.CSV);
        config.setDoSynonyms(true);
        config.setSynonymLayout(ChecklistSynonymLayout.SEPARATE_TABLE);
        config.setCreateZipFile(false);

        assertEquals(ExportResultType.FILE_HANDLE, config.getResultType());
        assertTrue(config.hasMultipleCsvFiles());

        config.setOutputFormat(ChecklistOutputFormat.ODS);
        assertEquals(ExportResultType.FILE_HANDLE, config.getResultType());

        config.setOutputFormat(ChecklistOutputFormat.XLSX);
        assertEquals(ExportResultType.FILE_HANDLE, config.getResultType());
    }

    @Test
    public void testActiveColumnsMinimumAndOptional() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        // Family, Genus, TaxonUUID, Fullname, Rank, TaxonStatus
        assertEquals(6, ChecklistColumn.activeColumns(config).size());
        assertTrue(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.FAMILY));
        assertTrue(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.GENUS));

        config.setIncludeNameCache(true);
        config.setIncludeAuthorship(true);
        config.setIncludeNameUuid(true);
        config.setDoSynonyms(true);
        config.setIncludeHybridInfo(true);
        config.setIncludePlacementStatus(true);
        config.setIncludeRevisionStatus(true);
        config.setIncludeNomenclaturalReference(true);
        config.setIncludeNomenclaturalStatus(true);

        assertTrue(ChecklistColumn.activeColumns(config).size() > 10);
        assertTrue(config.needsRecordTypeColumn());
        assertTrue(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.ACCEPTED_TAXON_UUID));
        assertFalse(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.ACCEPTED_TAXON_NAME));

        config.setIncludeAcceptedTaxonName(true);
        assertTrue(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.ACCEPTED_TAXON_NAME));
    }

    @Test
    public void testAcceptedTaxonLinkColumnsOmittedFromSeparateTaxaTable() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setDoSynonyms(true);
        config.setSynonymLayout(ChecklistSynonymLayout.SEPARATE_TABLE);
        config.setIncludeAcceptedTaxonName(true);

        assertFalse(ChecklistColumn.activeColumns(config, ChecklistTable.TAXA)
                .contains(ChecklistColumn.ACCEPTED_TAXON_UUID));
        assertFalse(ChecklistColumn.activeColumns(config, ChecklistTable.TAXA)
                .contains(ChecklistColumn.ACCEPTED_TAXON_NAME));
        assertTrue(ChecklistColumn.activeColumns(config, ChecklistTable.TAXA)
                .contains(ChecklistColumn.RECORD_TYPE));

        assertTrue(ChecklistColumn.activeColumns(config, ChecklistTable.SYNONYMS)
                .contains(ChecklistColumn.ACCEPTED_TAXON_UUID));
        assertTrue(ChecklistColumn.activeColumns(config, ChecklistTable.SYNONYMS)
                .contains(ChecklistColumn.ACCEPTED_TAXON_NAME));

        assertTrue(ChecklistColumn.activeColumns(config, ChecklistTable.CHECKLIST)
                .contains(ChecklistColumn.ACCEPTED_TAXON_UUID));
    }

    @Test
    public void testHasNameIdentityColumn() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeTaxonUuid(false);
        config.setIncludeFullName(false);
        config.setIncludeNameCache(false);
        config.setIncludeNameUuid(false);
        assertFalse(config.hasNameIdentityColumn());

        config.setIncludeNameCache(true);
        assertTrue(config.hasNameIdentityColumn());
    }
}
