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
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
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
        try (XSSFWorkbook workbook = new XSSFWorkbook();
                ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            CellStyle headerStyle = createHeaderStyle(workbook);
            for (ChecklistTableData table : tables) {
                List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config, table.getTable());
                Sheet sheet = workbook.createSheet(table.getTable().getSheetName());
                int rowIndex = 0;
                if (config.isIncludeHeaderLines()) {
                    writeRow(sheet.createRow(rowIndex++), ChecklistColumn.headers(columns, config), headerStyle);
                }
                for (ChecklistRow checklistRow : table.getRows()) {
                    writeRow(sheet.createRow(rowIndex++), ChecklistColumn.values(columns, checklistRow), null);
                }
                applyColumnWidths(sheet,
                        ChecklistSpreadsheetLayout.columnWidthsInChars(columns, table,
                                config.isIncludeHeaderLines(), config));
            }
            workbook.write(baos);
            return baos.toByteArray();
        }
    }

    private static CellStyle createHeaderStyle(XSSFWorkbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }

    private static void writeRow(Row row, String[] values, CellStyle style) {
        for (int i = 0; i < values.length; i++) {
            Cell cell = row.createCell(i);
            cell.setCellValue(values[i] == null ? "" : values[i]);
            if (style != null) {
                cell.setCellStyle(style);
            }
        }
    }

    private static void applyColumnWidths(Sheet sheet, int[] widthsInChars) {
        for (int i = 0; i < widthsInChars.length; i++) {
            // POI column width unit: 1/256 of a character width
            sheet.setColumnWidth(i, widthsInChars[i] * 256);
        }
    }
}
