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
import org.odftoolkit.odfdom.doc.table.OdfTableRow;

/**
 * ODS serialization for checklist tables (one sheet per table).
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistOdsWriter {

    public byte[] write(List<ChecklistTableData> tables, ChecklistExportConfigurator config) throws Exception {
        List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config);
        OdfSpreadsheetDocument document = OdfSpreadsheetDocument.newSpreadsheetDocument();

        for (int t = 0; t < tables.size(); t++) {
            ChecklistTableData tableData = tables.get(t);
            OdfTable table;
            if (t == 0) {
                table = document.getTableList().get(0);
            } else {
                table = OdfTable.newTable(document);
            }
            table.setTableName(tableData.getTable().getSheetName());
            fillTable(table, tableData, columns, config);
        }

        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos);
        document.close();
        return baos.toByteArray();
    }

    private void fillTable(OdfTable table, ChecklistTableData tableData, List<ChecklistColumn> columns,
            ChecklistExportConfigurator config) {
        int rowIndex = 0;
        if (config.isIncludeHeaderLines()) {
            writeRow(table, rowIndex++, ChecklistColumn.headers(columns));
        }
        for (ChecklistRow row : tableData.getRows()) {
            writeRow(table, rowIndex++, ChecklistColumn.values(columns, row));
        }
    }

    private void writeRow(OdfTable table, int rowIndex, String[] values) {
        ensureRowCount(table, rowIndex + 1);
        OdfTableRow row = table.getRowByIndex(rowIndex);
        for (int i = 0; i < values.length; i++) {
            OdfTableCell cell = row.getCellByIndex(i);
            cell.setStringValue(values[i] == null ? "" : values[i]);
        }
    }

    private void ensureRowCount(OdfTable table, int requiredRows) {
        while (table.getRowCount() < requiredRows) {
            table.appendRow();
        }
    }
}
