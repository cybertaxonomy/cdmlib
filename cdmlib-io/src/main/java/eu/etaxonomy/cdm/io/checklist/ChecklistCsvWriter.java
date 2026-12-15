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
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * CSV (and optional ZIP) serialization for checklist tables.
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistCsvWriter {

    public Map<String, byte[]> writeTables(List<ChecklistTableData> tables, ChecklistExportConfigurator config)
            throws IOException {
        Map<String, byte[]> result = new LinkedHashMap<>();
        for (ChecklistTableData table : tables) {
            List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config, table.getTable());
            result.put(table.getTable().csvFileName(), writeSingleTable(table, columns, config));
        }
        return result;
    }

    public byte[] writeSingleBytes(List<ChecklistTableData> tables, ChecklistExportConfigurator config)
            throws IOException {
        Map<String, byte[]> files = writeTables(tables, config);
        if (files.size() == 1) {
            return files.values().iterator().next();
        }
        if (config.isCreateZipFile()) {
            return zip(files);
        }
        // Caller should use map result type when zip is off; still return first file as fallback.
        return files.values().iterator().next();
    }

    public byte[] zip(Map<String, byte[]> files) throws IOException {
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

    private byte[] writeSingleTable(ChecklistTableData table, List<ChecklistColumn> columns,
            ChecklistExportConfigurator config) throws IOException {
        Charset charset = Charset.forName(config.getEncoding());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (Writer writer = new OutputStreamWriter(baos, charset)) {
            if (config.isIncludeHeaderLines()) {
                writeLine(writer, ChecklistColumn.headers(columns, config), config);
            }
            for (ChecklistRow row : table.getRows()) {
                writeLine(writer, ChecklistColumn.values(columns, row), config);
            }
            writer.flush();
        }
        return baos.toByteArray();
    }

    static void writeLine(Writer writer, String[] values, ChecklistExportConfigurator config)
            throws IOException {
        String enclosed = config.getFieldsEnclosedBy();
        String terminated = config.getFieldsTerminatedBy();
        for (int i = 0; i < values.length; i++) {
            if (i > 0) {
                writer.write(terminated);
            }
            writer.write(enclosed);
            writer.write(escape(values[i], enclosed, config.getLinesTerminatedBy()));
            writer.write(enclosed);
        }
        writer.write(config.getLinesTerminatedBy());
    }

    private static String escape(String value, String enclosedBy, String lineEnd) {
        if (value == null) {
            return "";
        }
        String result = value.replace(enclosedBy, enclosedBy + enclosedBy);
        result = result.replace("\r\n", "\\r");
        result = result.replace("\r", "\\r");
        result = result.replace("\n", "\\r");
        if (lineEnd != null && !lineEnd.isEmpty()) {
            result = result.replace(lineEnd, "\\r");
        }
        return result;
    }
}
