/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.util.Arrays;
import java.util.List;

/**
 * Shared spreadsheet layout helpers for XLSX / ODS checklist export
 * (header styling and column widths are applied by the respective writers).
 *
 * @author muellera
 * @since 14.12.2026
 */
final class ChecklistSpreadsheetLayout {

    static final int MIN_COLUMN_CHARS = 5;
    static final int MAX_COLUMN_CHARS = 50;

    /** Approximate millimeter width per character for ODS column sizing. */
    static final int ODS_MM_PER_CHAR = 2;

    private ChecklistSpreadsheetLayout() {
    }

    /**
     * Computes per-column character widths from headers and data rows,
     * clamped to {@link #MIN_COLUMN_CHARS}…{@link #MAX_COLUMN_CHARS}.
     */
    static int[] columnWidthsInChars(List<ChecklistColumn> columns, ChecklistTableData table,
            boolean includeHeaders) {
        return columnWidthsInChars(columns, table, includeHeaders, null);
    }

    static int[] columnWidthsInChars(List<ChecklistColumn> columns, ChecklistTableData table,
            boolean includeHeaders, ChecklistExportConfigurator config) {
        int[] widths = new int[columns.size()];
        Arrays.fill(widths, MIN_COLUMN_CHARS);
        if (includeHeaders) {
            String[] headers = ChecklistColumn.headers(columns, config);
            for (int i = 0; i < headers.length; i++) {
                widths[i] = clamp(length(headers[i]));
            }
        }
        for (ChecklistRow row : table.getRows()) {
            String[] values = ChecklistColumn.values(columns, row);
            for (int i = 0; i < values.length; i++) {
                widths[i] = Math.max(widths[i], clamp(length(values[i])));
            }
        }
        return widths;
    }

    /**
     * Initial column widths from headers only (for streaming writers).
     */
    static int[] initialColumnWidths(List<ChecklistColumn> columns, ChecklistExportConfigurator config) {
        int[] widths = new int[columns.size()];
        Arrays.fill(widths, MIN_COLUMN_CHARS);
        if (config != null && config.isIncludeHeaderLines()) {
            String[] headers = ChecklistColumn.headers(columns, config);
            for (int i = 0; i < headers.length; i++) {
                widths[i] = clamp(length(headers[i]));
            }
        }
        return widths;
    }

    /**
     * Widens {@code widths} in place from one data row (streaming).
     */
    static void noteValues(int[] widths, String[] values) {
        if (widths == null || values == null) {
            return;
        }
        int n = Math.min(widths.length, values.length);
        for (int i = 0; i < n; i++) {
            widths[i] = Math.max(widths[i], clamp(length(values[i])));
        }
    }

    private static int length(String value) {
        return value == null ? 0 : value.length();
    }

    private static int clamp(int chars) {
        return Math.max(MIN_COLUMN_CHARS, Math.min(MAX_COLUMN_CHARS, chars));
    }
}
