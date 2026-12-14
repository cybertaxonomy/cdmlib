/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

/**
 * XLSX serialization for checklist tables (one sheet per table).
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistExcelWriter {

    public byte[] write(List<ChecklistTableData> tables, ChecklistExportConfigurator config) throws IOException {
        List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config);
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            for (ChecklistTableData table : tables) {
                Sheet sheet = workbook.createSheet(table.getTable().getSheetName());
                int rowIndex = 0;
                if (config.isIncludeHeaderLines()) {
                    writeRow(sheet.createRow(rowIndex++), ChecklistColumn.headers(columns));
                }
                for (ChecklistRow checklistRow : table.getRows()) {
                    writeRow(sheet.createRow(rowIndex++), ChecklistColumn.values(columns, checklistRow));
                }
            }
            workbook.write(baos);
            return baos.toByteArray();
        }
    }

    private void writeRow(Row row, String[] values) {
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(values[i] == null ? "" : values[i]);
        }
    }
}
