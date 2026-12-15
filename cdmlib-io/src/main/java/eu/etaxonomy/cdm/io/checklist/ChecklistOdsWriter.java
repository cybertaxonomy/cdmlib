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
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistOdsWriter {

    private static final String HEADER_BACKGROUND = "#D9D9D9";

    public byte[] write(List<ChecklistTableData> tables, ChecklistExportConfigurator config) throws Exception {
        OdfSpreadsheetDocument document = OdfSpreadsheetDocument.newSpreadsheetDocument();
        OdfStyle headerStyle = createHeaderStyle(document);

        for (int t = 0; t < tables.size(); t++) {
            ChecklistTableData tableData = tables.get(t);
            List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config, tableData.getTable());
            OdfTable table;
            if (t == 0) {
                table = document.getTableList().get(0);
            } else {
                table = OdfTable.newTable(document);
            }
            table.setTableName(tableData.getTable().getSheetName());
            fillTable(table, tableData, columns, config, headerStyle);
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos);
        document.close();
        return baos.toByteArray();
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
