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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/**
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistSpreadsheetLayoutTest {

    @Test
    public void testColumnWidthsClampAndContent() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config);

        ChecklistRow shortRow = new ChecklistRow();
        shortRow.setFullName("Ab");
        ChecklistRow longRow = new ChecklistRow();
        longRow.setFullName("X".repeat(80));
        longRow.setTaxonUuid(UUID.fromString("12345678-1234-1234-1234-123456789012"));

        ChecklistTableData table = new ChecklistTableData(ChecklistTable.CHECKLIST);
        table.add(shortRow);
        table.add(longRow);

        int[] widths = ChecklistSpreadsheetLayout.columnWidthsInChars(columns, table, true);
        assertEquals(columns.size(), widths.length);

        int fullNameIndex = columns.indexOf(ChecklistColumn.FULL_NAME);
        assertEquals(ChecklistSpreadsheetLayout.MAX_COLUMN_CHARS, widths[fullNameIndex]);

        int uuidIndex = columns.indexOf(ChecklistColumn.TAXON_UUID);
        // UUID string is 36 chars; header "TaxonUUID" is shorter
        assertEquals(36, widths[uuidIndex]);

        for (int width : widths) {
            assertTrue(width >= ChecklistSpreadsheetLayout.MIN_COLUMN_CHARS);
            assertTrue(width <= ChecklistSpreadsheetLayout.MAX_COLUMN_CHARS);
        }
    }
}
