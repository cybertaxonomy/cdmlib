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
import java.util.List;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.io.common.ExportFileHandle;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportResultType;
import eu.etaxonomy.cdm.io.common.ExportTempFileStore;

/**
 * @author muellera
 * @since 17.12.2026
 */
public class ChecklistExcelStatisticsWriterTest {

    @Test
    public void statisticsSheetIsWrittenToXlsx() throws Exception {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setOutputFormat(ChecklistOutputFormat.XLSX);
        config.setIncludeStatistics(true);
        config.setIncludeHeaderLines(true);

        ExportTempFileStore store = ExportTempFileStore.getShared();
        ChecklistExportSink sink = ChecklistExportSink.open(config, store);

        ChecklistRow accepted = new ChecklistRow();
        accepted.setFullName("Poa annua L.");
        accepted.setRank("Species");
        accepted.setRankOrderIndex(70);
        sink.write(ChecklistTable.CHECKLIST, accepted);

        ChecklistStatisticsCollector collector = new ChecklistStatisticsCollector(false);
        collector.recordAccepted(accepted, List.of());
        sink.writeStatistics(collector.toSheet());

        ExportResult result = ExportResult.NewInstance(ExportResultType.FILE_HANDLE);
        sink.finish(result);

        ExportFileHandle handle = result.getExportFileHandle();
        assertNotNull(handle);
        byte[] bytes = store.readAll(handle.getToken());
        store.release(handle.getToken());
        assertTrue(bytes.length > 0);

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(bytes))) {
            assertEquals(2, workbook.getNumberOfSheets());
            assertEquals("Checklist", workbook.getSheetName(0));
            assertEquals("Statistics", workbook.getSheetName(1));
            Sheet stats = workbook.getSheet("Statistics");
            assertNotNull(stats);
            assertTrue(stats.getPhysicalNumberOfRows() >= 2, "header + at least Total row");
            assertEquals("Rank", stats.getRow(0).getCell(0).getStringCellValue());
            assertEquals("Accepted taxa", stats.getRow(0).getCell(1).getStringCellValue());
        }
    }
}
