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
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportType;

/**
 * Streams checklist rows to CSV (one stream per table) without buffering all rows.
 *
 * @author muellera
 * @since 15.12.2026
 */
class ChecklistCsvStreamWriter implements ChecklistExportSink {

    private final ChecklistExportConfigurator config;
    private final Charset charset;
    private final Map<ChecklistTable, TableStream> streams = new EnumMap<>(ChecklistTable.class);
    private boolean finished;

    static ChecklistCsvStreamWriter open(ChecklistExportConfigurator config) throws Exception {
        ChecklistCsvStreamWriter writer = new ChecklistCsvStreamWriter(config);
        writer.openTables();
        return writer;
    }

    private ChecklistCsvStreamWriter(ChecklistExportConfigurator config) {
        this.config = config;
        this.charset = Charset.forName(config.getEncoding());
    }

    private void openTables() throws Exception {
        for (ChecklistTable table : tablesToOpen(config)) {
            List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config, table);
            TableStream stream = new TableStream(columns);
            if (config.isIncludeHeaderLines()) {
                ChecklistCsvWriter.writeLine(stream.writer, ChecklistColumn.headers(columns, config), config);
            }
            streams.put(table, stream);
        }
    }

    static List<ChecklistTable> tablesToOpen(ChecklistExportConfigurator config) {
        java.util.ArrayList<ChecklistTable> tables = new java.util.ArrayList<>();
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
        return tables;
    }

    @Override
    public void write(ChecklistTable table, ChecklistRow row) throws Exception {
        if (finished || row == null) {
            return;
        }
        TableStream stream = streams.get(table);
        if (stream == null) {
            throw new IllegalStateException("No CSV stream opened for table " + table);
        }
        ChecklistCsvWriter.writeLine(stream.writer,
                ChecklistColumn.values(stream.columns, row), config);
    }

    @Override
    public void finish(ExportResult result) throws Exception {
        if (finished) {
            return;
        }
        finished = true;
        Map<String, byte[]> files = new LinkedHashMap<>();
        for (Map.Entry<ChecklistTable, TableStream> entry : streams.entrySet()) {
            entry.getValue().writer.flush();
            files.put(entry.getKey().csvFileName(), entry.getValue().baos.toByteArray());
            entry.getValue().writer.close();
        }
        streams.clear();

        if (files.size() == 1) {
            result.addExportData(files.values().iterator().next());
        } else if (config.isCreateZipFile()) {
            result.addExportData(zip(files));
        } else {
            for (Map.Entry<String, byte[]> entry : files.entrySet()) {
                result.putExportData(entry.getKey(), entry.getValue());
            }
        }
        result.setExportType(ExportType.CHECKLIST);
    }

    @Override
    public void close() throws Exception {
        if (!finished) {
            for (TableStream stream : streams.values()) {
                try {
                    stream.writer.close();
                } catch (Exception ignore) {
                    // best-effort cleanup
                }
            }
            streams.clear();
            finished = true;
        }
    }

    private static byte[] zip(Map<String, byte[]> files) throws Exception {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (ZipOutputStream zos = new ZipOutputStream(baos)) {
            for (Map.Entry<String, byte[]> entry : files.entrySet()) {
                zos.putNextEntry(new ZipEntry(entry.getKey()));
                zos.write(entry.getValue());
                zos.closeEntry();
            }
        }
        return baos.toByteArray();
    }

    private final class TableStream {
        private final List<ChecklistColumn> columns;
        private final ByteArrayOutputStream baos = new ByteArrayOutputStream();
        private final Writer writer;

        private TableStream(List<ChecklistColumn> columns) {
            this.columns = columns;
            this.writer = new OutputStreamWriter(baos, charset);
        }
    }
}
