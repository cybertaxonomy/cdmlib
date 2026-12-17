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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.FileNotFoundException;
import java.nio.charset.StandardCharsets;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.common.monitor.DefaultProgressMonitor;
import eu.etaxonomy.cdm.io.common.ExportFileHandle;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportTempFileStore;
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
        byte[] data = readExportPayload(result);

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
        byte[] data = readExportPayload(result);
        assertNotNull(data);
        assertTrue(data.length > 0);
        assertTrue(result.getExportType().equals(ExportType.CHECKLIST));
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml"
    })
    public void testExcelExportWithStatistics() throws Exception {
        ChecklistExportConfigurator config = newConfigurator();
        config.setOutputFormat(ChecklistOutputFormat.XLSX);
        config.setIncludeStatistics(true);

        ExportResult result = defaultExport.invoke(config);
        testExceptionsErrorsWarnings(result);
        byte[] data = readExportPayload(result);
        assertNotNull(data);
        assertTrue(data.length > 0);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(data))) {
            assertTrue(workbook.getNumberOfSheets() >= 2,
                    "Expected checklist data sheet plus Statistics");
            assertNotNull(workbook.getSheet("Statistics"), "Statistics sheet missing");
            assertTrue(workbook.getSheet("Statistics").getPhysicalNumberOfRows() >= 2,
                    "Statistics sheet should have header and data/total rows");
        }
    }

    private byte[] readExportPayload(ExportResult result) {
        Object dataObj = checkAndGetData(result);
        if (dataObj instanceof ExportFileHandle) {
            ExportFileHandle handle = (ExportFileHandle) dataObj;
            byte[] bytes = ExportTempFileStore.getShared().readAll(handle.getToken());
            ExportTempFileStore.getShared().release(handle.getToken());
            return bytes;
        }
        assertTrue(dataObj instanceof byte[], "Expected byte[] or ExportFileHandle");
        return (byte[]) dataObj;
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml"
    })
    public void testProgressMonitorOrientedOnTaxonCount() {
        ChecklistExportConfigurator config = newConfigurator();
        config.setOutputFormat(ChecklistOutputFormat.CSV);
        config.addClassificationFilter(classificationUuid);

        long expectedTaxa = taxonNodeService.count(config.getTaxonNodeFilter());
        assertTrue(expectedTaxa > 0, "Test data should contain taxon nodes to export");

        RecordingProgressMonitor monitor = new RecordingProgressMonitor();
        config.setProgressMonitor(monitor);

        ExportResult result = defaultExport.invoke(config);
        testExceptionsErrorsWarnings(result);
        assertNotNull(checkAndGetData(result));

        // countSteps = filter(~5%) + taxa + write(1)
        int taxonTicks = (int) Math.max(expectedTaxa, 1);
        int filterTicks = Math.max(1, (int) Math.round(taxonTicks * 5 / 95.0));
        int expectedTotal = filterTicks + taxonTicks + 1;
        assertEquals(expectedTotal, monitor.getTotalWork(),
                "Main progress monitor total work should include filter, taxa and write ticks");
        assertEquals(100.0, monitor.getPercentage(), 0.5,
                "Progress should reach completion after export");
        assertTrue(monitor.getWorkDone() >= monitor.getTotalWork() - 0.01,
                "Work done should cover the planned total");
    }

    @Override
    protected ChecklistExportConfigurator newConfigurator() {
        return ChecklistExportConfigurator.NewInstance();
    }

    /**
     * Exposes {@link DefaultProgressMonitor} totals for assertions.
     */
    private static final class RecordingProgressMonitor extends DefaultProgressMonitor {
        int getTotalWork() {
            return totalWork;
        }

        double getWorkDone() {
            return workDone;
        }
    }

    @Override
    public void createTestDataSet() throws FileNotFoundException {}
}
