/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;

import eu.etaxonomy.cdm.io.common.ExportFileHandle;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportTempFileStore;
import eu.etaxonomy.cdm.io.common.ExportType;
import eu.etaxonomy.cdm.io.common.IExportTempFileStore;

/**
 * Streams checklist rows to an XLSX temp file via {@link SXSSFWorkbook}.
 *
 * @author muellera
 * @since 15.12.2026
 */
class ChecklistExcelStreamWriter implements ChecklistExportSink {

    private static final int SXSSF_WINDOW_SIZE = 100;

    private final ChecklistExportConfigurator config;
    private final IExportTempFileStore tempFileStore;
    private final SXSSFWorkbook workbook;
    private final CellStyle headerStyle;
    private final Map<ChecklistTable, SheetState> sheets = new EnumMap<>(ChecklistTable.class);
    private final Path tempFile;
    private boolean finished;

    static ChecklistExcelStreamWriter open(ChecklistExportConfigurator config, IExportTempFileStore tempFileStore)
            throws Exception {
        return new ChecklistExcelStreamWriter(config, tempFileStore);
    }

    private ChecklistExcelStreamWriter(ChecklistExportConfigurator config, IExportTempFileStore tempFileStore)
            throws Exception {
        this.config = config;
        this.tempFileStore = tempFileStore != null ? tempFileStore : ExportTempFileStore.getShared();
        this.tempFile = Files.createTempFile("cdm-checklist-", ".xlsx");
        this.workbook = new SXSSFWorkbook(SXSSF_WINDOW_SIZE);
        this.headerStyle = createHeaderStyle(workbook);
        for (ChecklistTable table : ChecklistCsvStreamWriter.tablesToOpen(config)) {
            if (table == ChecklistTable.STATISTICS) {
                // Column layout is dynamic; sheet is created here, rows written in writeStatistics.
                Sheet sheet = workbook.createSheet(table.getSheetName());
                sheets.put(table, new SheetState(sheet, List.of(), new int[0], 0));
                continue;
            }
            List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config, table);
            Sheet sheet = workbook.createSheet(table.getSheetName());
            int[] widths = ChecklistSpreadsheetLayout.initialColumnWidths(columns, config);
            int rowIndex = 0;
            if (config.isIncludeHeaderLines()) {
                writeRow(sheet.createRow(rowIndex++), ChecklistColumn.headers(columns, config), headerStyle);
            }
            sheets.put(table, new SheetState(sheet, columns, widths, rowIndex));
        }
    }

    @Override
    public void write(ChecklistTable table, ChecklistRow row) throws Exception {
        if (finished || row == null) {
            return;
        }
        if (table == ChecklistTable.STATISTICS) {
            throw new IllegalStateException("Statistics rows must be written via writeStatistics");
        }
        SheetState state = sheets.get(table);
        if (state == null) {
            throw new IllegalStateException("No XLSX sheet opened for table " + table);
        }
        String[] values = ChecklistColumn.values(state.columns, row);
        writeRow(state.sheet.createRow(state.rowIndex++), values, null);
        ChecklistSpreadsheetLayout.noteValues(state.widths, values);
    }

    @Override
    public void writeStatistics(ChecklistStatisticsSheet sheet) throws Exception {
        if (finished || sheet == null) {
            return;
        }
        SheetState state = sheets.get(ChecklistTable.STATISTICS);
        if (state == null) {
            throw new IllegalStateException("No XLSX sheet opened for statistics");
        }
        if (state.rowIndex > 0 || state.widths.length > 0) {
            throw new IllegalStateException("Statistics sheet already written");
        }
        String[] headers = sheet.getHeaders();
        int[] widths = new int[headers.length];
        for (int i = 0; i < headers.length; i++) {
            widths[i] = Math.max(ChecklistSpreadsheetLayout.MIN_COLUMN_CHARS,
                    headers[i] == null ? 0 : headers[i].length());
        }
        int rowIndex = 0;
        if (config.isIncludeHeaderLines()) {
            writeRow(state.sheet.createRow(rowIndex++), headers, headerStyle);
            ChecklistSpreadsheetLayout.noteValues(widths, headers);
        }
        for (String[] values : sheet.getRows()) {
            writeRow(state.sheet.createRow(rowIndex++), values, null);
            ChecklistSpreadsheetLayout.noteValues(widths, values);
        }
        state.widths = widths;
        state.rowIndex = rowIndex;
    }

    @Override
    public void finish(ExportResult result) throws Exception {
        if (finished) {
            return;
        }
        finished = true;
        for (SheetState state : sheets.values()) {
            for (int i = 0; i < state.widths.length; i++) {
                state.sheet.setColumnWidth(i, state.widths[i] * 256);
            }
        }
        try (OutputStream out = Files.newOutputStream(tempFile)) {
            workbook.write(out);
        } finally {
            workbook.close();
        }
        ExportFileHandle handle = tempFileStore.register(tempFile, "checklist.xlsx",
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        result.setExportFileHandle(handle);
        result.setExportType(ExportType.CHECKLIST);
    }

    @Override
    public void close() throws Exception {
        if (!finished) {
            try {
                workbook.close();
            } catch (Exception ignore) {
                // best-effort
            }
            try {
                Files.deleteIfExists(tempFile);
            } catch (Exception ignore) {
                // best-effort
            }
            finished = true;
        }
    }

    private static CellStyle createHeaderStyle(SXSSFWorkbook workbook) {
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

    private static final class SheetState {
        private final Sheet sheet;
        private final List<ChecklistColumn> columns;
        private int[] widths;
        private int rowIndex;

        private SheetState(Sheet sheet, List<ChecklistColumn> columns, int[] widths, int rowIndex) {
            this.sheet = sheet;
            this.columns = columns;
            this.widths = widths;
            this.rowIndex = rowIndex;
        }
    }
}
