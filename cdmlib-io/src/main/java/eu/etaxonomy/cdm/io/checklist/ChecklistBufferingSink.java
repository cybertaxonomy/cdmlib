/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import eu.etaxonomy.cdm.io.common.ExportFileHandle;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportTempFileStore;
import eu.etaxonomy.cdm.io.common.ExportType;
import eu.etaxonomy.cdm.io.common.IExportTempFileStore;

/**
 * Buffers all rows in memory and writes ODS at {@link #finish(ExportResult)} to a
 * temp file ({@code FILE_HANDLE}). Row buffering remains necessary with ODFDOM.
 *
 * @author muellera
 * @since 15.12.2026
 */
class ChecklistBufferingSink implements ChecklistExportSink {

    private final ChecklistExportConfigurator config;
    private final IExportTempFileStore tempFileStore;
    private final Map<ChecklistTable, ChecklistTableData> tables = new EnumMap<>(ChecklistTable.class);
    private ChecklistStatisticsSheet statisticsSheet;
    private boolean finished;

    static ChecklistBufferingSink open(ChecklistExportConfigurator config, IExportTempFileStore tempFileStore) {
        ChecklistBufferingSink sink = new ChecklistBufferingSink(config, tempFileStore);
        for (ChecklistTable table : ChecklistCsvStreamWriter.tablesToOpen(config)) {
            if (table == ChecklistTable.STATISTICS) {
                continue;
            }
            sink.tables.put(table, new ChecklistTableData(table));
        }
        return sink;
    }

    private ChecklistBufferingSink(ChecklistExportConfigurator config, IExportTempFileStore tempFileStore) {
        this.config = config;
        this.tempFileStore = tempFileStore != null ? tempFileStore : ExportTempFileStore.getShared();
    }

    @Override
    public void write(ChecklistTable table, ChecklistRow row) {
        if (finished || row == null) {
            return;
        }
        if (table == ChecklistTable.STATISTICS) {
            throw new IllegalStateException("Statistics rows must be written via writeStatistics");
        }
        ChecklistTableData data = tables.get(table);
        if (data == null) {
            throw new IllegalStateException("No buffer opened for table " + table);
        }
        data.add(row);
    }

    @Override
    public void writeStatistics(ChecklistStatisticsSheet sheet) {
        if (finished || sheet == null) {
            return;
        }
        if (statisticsSheet != null) {
            throw new IllegalStateException("Statistics sheet already written");
        }
        statisticsSheet = sheet;
    }

    @Override
    public void finish(ExportResult result) throws Exception {
        if (finished) {
            return;
        }
        finished = true;
        List<ChecklistTableData> ordered = new ArrayList<>();
        for (ChecklistTable table : ChecklistCsvStreamWriter.tablesToOpen(config)) {
            if (table == ChecklistTable.STATISTICS) {
                continue;
            }
            ChecklistTableData data = tables.get(table);
            if (data != null) {
                ordered.add(data);
            }
        }

        Path tempFile = Files.createTempFile("cdm-checklist-", ".ods");
        new ChecklistOdsWriter().write(ordered, config, tempFile, statisticsSheet);
        ExportFileHandle handle = tempFileStore.register(tempFile, "checklist.ods",
                "application/vnd.oasis.opendocument.spreadsheet");
        result.setExportFileHandle(handle);
        result.setExportType(ExportType.CHECKLIST);
        tables.clear();
        statisticsSheet = null;
    }

    @Override
    public void close() {
        finished = true;
        tables.clear();
        statisticsSheet = null;
    }
}
