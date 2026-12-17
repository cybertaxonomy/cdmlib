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
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.odftoolkit.odfdom.doc.OdfSpreadsheetDocument;
import org.odftoolkit.odfdom.doc.table.OdfTable;
import org.odftoolkit.odfdom.doc.table.OdfTableCell;
import org.odftoolkit.odfdom.doc.table.OdfTableColumn;
import org.odftoolkit.odfdom.doc.table.OdfTableRow;
import org.odftoolkit.odfdom.dom.OdfContentDom;
import org.odftoolkit.odfdom.dom.style.OdfStyleFamily;
import org.odftoolkit.odfdom.dom.style.props.OdfTableCellProperties;
import org.odftoolkit.odfdom.dom.style.props.OdfTextProperties;
import org.odftoolkit.odfdom.incubator.doc.style.OdfStyle;
import org.odftoolkit.odfdom.type.Color;

/**
 * ODS serialization for checklist tables (one sheet per table).
 * <p>
 * Not recommended for large exports: ODFDOM keeps the workbook as an in-memory DOM,
 * so memory grows with the number of rows. Prefer CSV or XLSX for large classifications.
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistOdsWriter {

    private static final String HEADER_BACKGROUND = "#D9D9D9";

    public byte[] write(List<ChecklistTableData> tables, ChecklistExportConfigurator config) throws Exception {
        return write(tables, config, (ChecklistStatisticsSheet) null);
    }

    public byte[] write(List<ChecklistTableData> tables, ChecklistExportConfigurator config,
            ChecklistStatisticsSheet statistics) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        write(tables, config, baos, statistics);
        return baos.toByteArray();
    }

    /**
     * Writes the ODS workbook to a file (preferred for {@code FILE_HANDLE} exports).
     */
    public void write(List<ChecklistTableData> tables, ChecklistExportConfigurator config, Path target)
            throws Exception {
        write(tables, config, target, null);
    }

    public void write(List<ChecklistTableData> tables, ChecklistExportConfigurator config, Path target,
            ChecklistStatisticsSheet statistics) throws Exception {
        try (OutputStream out = Files.newOutputStream(target)) {
            write(tables, config, out, statistics);
        }
    }

    public void write(List<ChecklistTableData> tables, ChecklistExportConfigurator config, OutputStream out)
            throws Exception {
        write(tables, config, out, null);
    }

    public void write(List<ChecklistTableData> tables, ChecklistExportConfigurator config, OutputStream out,
            ChecklistStatisticsSheet statistics) throws Exception {
        OdfSpreadsheetDocument document = OdfSpreadsheetDocument.newSpreadsheetDocument();
        OdfStyle headerStyle = createHeaderStyle(document);

        int sheetIndex = 0;
        for (int t = 0; t < tables.size(); t++) {
            ChecklistTableData tableData = tables.get(t);
            List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config, tableData.getTable());
            OdfTable table = nextTable(document, sheetIndex++);
            table.setTableName(tableData.getTable().getSheetName());
            fillTable(table, tableData, columns, config, headerStyle);
        }
        if (statistics != null) {
            OdfTable table = nextTable(document, sheetIndex);
            table.setTableName(ChecklistTable.STATISTICS.getSheetName());
            fillStatisticsTable(table, statistics, config, headerStyle);
        }

        document.save(out);
        document.close();
    }

    private static OdfTable nextTable(OdfSpreadsheetDocument document, int sheetIndex) {
        if (sheetIndex == 0) {
            return document.getTableList(false).get(0);
        }
        return OdfTable.newTable(document);
    }

    private OdfStyle createHeaderStyle(OdfSpreadsheetDocument document) throws Exception {
        OdfContentDom contentDom = document.getContentDom();
        OdfStyle style = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.TableCell);
        style.setProperty(OdfTextProperties.FontWeight, "bold");
        style.setProperty(OdfTableCellProperties.BackgroundColor, HEADER_BACKGROUND);
        return style;
    }

    private void fillTable(OdfTable table, ChecklistTableData tableData, List<ChecklistColumn> columns,
            ChecklistExportConfigurator config, OdfStyle headerStyle) {
        int rowIndex = 0;
        if (config.isIncludeHeaderLines()) {
            writeRow(table, rowIndex++, ChecklistColumn.headers(columns, config), headerStyle);
        }
        for (ChecklistRow row : tableData.getRows()) {
            writeRow(table, rowIndex++, ChecklistColumn.values(columns, row), null);
        }
        applyColumnWidths(table,
                ChecklistSpreadsheetLayout.columnWidthsInChars(columns, tableData,
                        config.isIncludeHeaderLines(), config));
    }

    private void fillStatisticsTable(OdfTable table, ChecklistStatisticsSheet statistics,
            ChecklistExportConfigurator config, OdfStyle headerStyle) {
        int rowIndex = 0;
        String[] headers = statistics.getHeaders();
        if (config.isIncludeHeaderLines()) {
            writeRow(table, rowIndex++, headers, headerStyle);
        }
        for (String[] row : statistics.getRows()) {
            writeRow(table, rowIndex++, row, null);
        }
        int[] widths = new int[headers.length];
        java.util.Arrays.fill(widths, ChecklistSpreadsheetLayout.MIN_COLUMN_CHARS);
        if (config.isIncludeHeaderLines()) {
            ChecklistSpreadsheetLayout.noteValues(widths, headers);
        }
        for (String[] row : statistics.getRows()) {
            ChecklistSpreadsheetLayout.noteValues(widths, row);
        }
        applyColumnWidths(table, widths);
    }

    private void writeRow(OdfTable table, int rowIndex, String[] values, OdfStyle headerStyle) {
        ensureRowCount(table, rowIndex + 1);
        ensureColumnCount(table, values.length);
        OdfTableRow row = table.getRowByIndex(rowIndex);
        for (int i = 0; i < values.length; i++) {
            OdfTableCell cell = row.getCellByIndex(i);
            cell.setStringValue(values[i] == null ? "" : values[i]);
            if (headerStyle != null) {
                cell.getOdfElement().setTableStyleNameAttribute(headerStyle.getStyleNameAttribute());
                // Reinforce background in case content writing cleared cell properties.
                cell.setCellBackgroundColor(new Color(HEADER_BACKGROUND));
            }
        }
    }

    private void applyColumnWidths(OdfTable table, int[] widthsInChars) {
        ensureColumnCount(table, widthsInChars.length);
        for (int i = 0; i < widthsInChars.length; i++) {
            OdfTableColumn column = table.getColumnByIndex(i);
            column.setWidth((long) widthsInChars[i] * ChecklistSpreadsheetLayout.ODS_MM_PER_CHAR);
        }
    }

    private void ensureRowCount(OdfTable table, int requiredRows) {
        while (table.getRowCount() < requiredRows) {
            table.appendRow();
        }
    }

    private void ensureColumnCount(OdfTable table, int requiredColumns) {
        while (table.getColumnCount() < requiredColumns) {
            table.appendColumn();
        }
    }
}
