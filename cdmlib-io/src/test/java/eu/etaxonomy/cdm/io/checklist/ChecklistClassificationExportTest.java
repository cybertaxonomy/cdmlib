/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportType;
import eu.etaxonomy.cdm.io.out.TaxonTreeExportTestBase;
import eu.etaxonomy.cdm.test.integration.spring.CdmDataSet;

/**
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistClassificationExportTest
        extends TaxonTreeExportTestBase<ChecklistExportConfigurator, ChecklistExportState> {

    @SuppressWarnings("unused")
    private static final Logger logger = LogManager.getLogger();

    @BeforeEach
    public void setUp() {
        createFullTestDataSet();
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml"
    })
    public void testCsvExport() {
        ChecklistExportConfigurator config = newConfigurator();
        config.setOutputFormat(ChecklistOutputFormat.CSV);
        config.setDoSynonyms(true);
        config.setSynonymLayout(ChecklistSynonymLayout.BELOW_TAXON);

        ExportResult result = defaultExport.invoke(config);
        Object dataObj = checkAndGetData(result);
        assertTrue(dataObj instanceof byte[]);
        byte[] data = (byte[]) dataObj;

        assertTrue(result.getExportType().equals(ExportType.CHECKLIST));
        String csv = new String(data, StandardCharsets.UTF_8);
        assertTrue(csv.contains("TaxonUUID"));
        assertTrue(csv.contains("Fullname"));
        assertTrue(csv.contains("RecordType"));
        assertTrue(csv.contains("AcceptedTaxonUUID"));
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml"
    })
    public void testExcelExport() {
        ChecklistExportConfigurator config = newConfigurator();
        config.setOutputFormat(ChecklistOutputFormat.XLSX);
        config.setDoSynonyms(true);
        config.setSynonymLayout(ChecklistSynonymLayout.SEPARATE_TABLE);

        ExportResult result = defaultExport.invoke(config);
        Object dataObj = checkAndGetData(result);
        assertTrue(dataObj instanceof byte[]);
        byte[] data = (byte[]) dataObj;
        assertNotNull(data);
        assertTrue(data.length > 0);
        assertTrue(result.getExportType().equals(ExportType.CHECKLIST));
    }

    @Override
    protected ChecklistExportConfigurator newConfigurator() {
        return ChecklistExportConfigurator.NewInstance();
    }

    @Override
    public void createTestDataSet() throws FileNotFoundException {}
}
