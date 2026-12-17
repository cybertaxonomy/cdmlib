/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.io.BufferedOutputStream;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import eu.etaxonomy.cdm.io.common.ExportFileHandle;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportTempFileStore;
import eu.etaxonomy.cdm.io.common.ExportType;
import eu.etaxonomy.cdm.io.common.IExportTempFileStore;

/**
 * Streams checklist rows to CSV temp file(s) without buffering all rows in memory.
 *
 * @author muellera
 * @since 15.12.2026
 */
class ChecklistCsvStreamWriter implements ChecklistExportSink {

    private final ChecklistExportConfigurator config;
    private final IExportTempFileStore tempFileStore;
    private final Charset charset;
    private final Map<ChecklistTable, TableStream> streams = new EnumMap<>(ChecklistTable.class);
    private boolean finished;

    static ChecklistCsvStreamWriter open(ChecklistExportConfigurator config, IExportTempFileStore tempFileStore)
            throws Exception {
        ChecklistCsvStreamWriter writer = new ChecklistCsvStreamWriter(config, tempFileStore);
        writer.openTables();
        return writer;
    }

    private ChecklistCsvStreamWriter(ChecklistExportConfigurator config, IExportTempFileStore tempFileStore) {
        this.config = config;
        this.tempFileStore = tempFileStore != null ? tempFileStore : ExportTempFileStore.getShared();
        this.charset = Charset.forName(config.getEncoding());
    }

    private void openTables() throws Exception {
        for (ChecklistTable table : tablesToOpen(config)) {
            List<ChecklistColumn> columns = table == ChecklistTable.STATISTICS
                    ? List.of()
                    : ChecklistColumn.activeColumns(config, table);
            Path path = Files.createTempFile("cdm-checklist-" + table.getFileBaseName() + "-", ".csv");
            TableStream stream = new TableStream(columns, path);
            if (config.isIncludeHeaderLines() && table != ChecklistTable.STATISTICS) {
                ChecklistCsvWriter.writeLine(stream.writer, ChecklistColumn.headers(columns, config), config);
            }
            streams.put(table, stream);
        }
    }

    static List<ChecklistTable> tablesToOpen(ChecklistExportConfigurator config) {
        List<ChecklistTable> tables = new ArrayList<>();
        if (config.needsSynonymTable()) {
            tables.add(ChecklistTable.TAXA);
            tables.add(ChecklistTable.SYNONYMS);
        } else {
            tables.add(ChecklistTable.CHECKLIST);
        }
        if (config.needsRelatedNameTable()) {
            tables.add(ChecklistTable.RELATED_NAMES);
        }
        if (config.needsDistributionTable()) {
            tables.add(ChecklistTable.DISTRIBUTIONS);
        }
        if (config.needsStatisticsTable()) {
            tables.add(ChecklistTable.STATISTICS);
        }
        return tables;
    }

    @Override
    public void write(ChecklistTable table, ChecklistRow row) throws Exception {
        if (finished || row == null) {
            return;
        }
        if (table == ChecklistTable.STATISTICS) {
            throw new IllegalStateException("Statistics rows must be written via writeStatistics");
        }
        TableStream stream = streams.get(table);
        if (stream == null) {
            throw new IllegalStateException("No CSV stream opened for table " + table);
        }
        ChecklistCsvWriter.writeLine(stream.writer,
                ChecklistColumn.values(stream.columns, row), config);
    }

    @Override
    public void writeStatistics(ChecklistStatisticsSheet sheet) throws Exception {
        if (finished || sheet == null) {
            return;
        }
        TableStream stream = streams.get(ChecklistTable.STATISTICS);
        if (stream == null) {
            throw new IllegalStateException("No CSV stream opened for statistics");
        }
        if (config.isIncludeHeaderLines()) {
            ChecklistCsvWriter.writeLine(stream.writer, sheet.getHeaders(), config);
        }
        for (String[] row : sheet.getRows()) {
            ChecklistCsvWriter.writeLine(stream.writer, row, config);
        }
    }

    @Override
    public void finish(ExportResult result) throws Exception {
        if (finished) {
            return;
        }
        finished = true;
        Map<String, Path> files = new LinkedHashMap<>();
        for (Map.Entry<ChecklistTable, TableStream> entry : streams.entrySet()) {
            entry.getValue().writer.flush();
            entry.getValue().writer.close();
            files.put(entry.getKey().csvFileName(), entry.getValue().path);
        }
        streams.clear();

        Path payload;
        String downloadName;
        String contentType;
        if (files.size() == 1) {
            Map.Entry<String, Path> only = files.entrySet().iterator().next();
            payload = only.getValue();
            downloadName = only.getKey();
            contentType = "text/csv";
        } else {
            // One downloadable artifact for remoting (even when UI did not request ZIP).
            payload = Files.createTempFile("cdm-checklist-", ".zip");
            try (ZipOutputStream zos = new ZipOutputStream(
                    new BufferedOutputStream(Files.newOutputStream(payload)))) {
                for (Map.Entry<String, Path> entry : files.entrySet()) {
                    zos.putNextEntry(new ZipEntry(entry.getKey()));
                    Files.copy(entry.getValue(), zos);
                    zos.closeEntry();
                    Files.deleteIfExists(entry.getValue());
                }
            }
            downloadName = "checklist.zip";
            contentType = "application/zip";
        }

        ExportFileHandle handle = tempFileStore.register(payload, downloadName, contentType);
        result.setExportFileHandle(handle);
        result.setExportType(ExportType.CHECKLIST);
    }

    @Override
    public void close() throws Exception {
        if (!finished) {
            for (TableStream stream : streams.values()) {
                try {
                    stream.writer.close();
                } catch (Exception ignore) {
                    // best-effort
                }
                try {
                    Files.deleteIfExists(stream.path);
                } catch (Exception ignore) {
                    // best-effort
                }
            }
            streams.clear();
            finished = true;
        }
    }

    private final class TableStream {
        private final List<ChecklistColumn> columns;
        private final Path path;
        private final Writer writer;

        private TableStream(List<ChecklistColumn> columns, Path path) throws Exception {
            this.columns = columns;
            this.path = path;
            this.writer = new OutputStreamWriter(
                    new BufferedOutputStream(Files.newOutputStream(path)), charset);
        }
    }
}
