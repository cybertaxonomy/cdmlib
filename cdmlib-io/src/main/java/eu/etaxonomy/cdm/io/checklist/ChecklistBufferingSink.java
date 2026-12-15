/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportType;

/**
 * Buffers all rows in memory and writes ODS (or any remaining batch format) at
 * {@link #finish(ExportResult)}. Prefer streaming sinks for CSV/XLSX.
 *
 * @author muellera
 * @since 15.12.2026
 */
class ChecklistBufferingSink implements ChecklistExportSink {

    private final ChecklistExportConfigurator config;
    private final Map<ChecklistTable, ChecklistTableData> tables = new EnumMap<>(ChecklistTable.class);
    private boolean finished;

    static ChecklistBufferingSink open(ChecklistExportConfigurator config) {
        ChecklistBufferingSink sink = new ChecklistBufferingSink(config);
        for (ChecklistTable table : ChecklistCsvStreamWriter.tablesToOpen(config)) {
            sink.tables.put(table, new ChecklistTableData(table));
        }
        return sink;
    }

    private ChecklistBufferingSink(ChecklistExportConfigurator config) {
        this.config = config;
    }

    @Override
    public void write(ChecklistTable table, ChecklistRow row) {
        if (finished || row == null) {
            return;
        }
        ChecklistTableData data = tables.get(table);
        if (data == null) {
            throw new IllegalStateException("No buffer opened for table " + table);
        }
        data.add(row);
    }

    @Override
    public void finish(ExportResult result) throws Exception {
        if (finished) {
            return;
        }
        finished = true;
        List<ChecklistTableData> ordered = new ArrayList<>();
        for (ChecklistTable table : ChecklistCsvStreamWriter.tablesToOpen(config)) {
            ChecklistTableData data = tables.get(table);
            if (data != null) {
                ordered.add(data);
            }
        }
        if (config.getOutputFormat() == ChecklistOutputFormat.ODS) {
            result.addExportData(new ChecklistOdsWriter().write(ordered, config));
        } else if (config.getOutputFormat() == ChecklistOutputFormat.XLSX) {
            result.addExportData(new ChecklistExcelWriter().write(ordered, config));
        } else {
            ChecklistCsvWriter csvWriter = new ChecklistCsvWriter();
            if (config.hasMultipleCsvFiles() && !config.isCreateZipFile()) {
                for (Map.Entry<String, byte[]> entry : csvWriter.writeTables(ordered, config).entrySet()) {
                    result.putExportData(entry.getKey(), entry.getValue());
                }
            } else {
                result.addExportData(csvWriter.writeSingleBytes(ordered, config));
            }
        }
        result.setExportType(ExportType.CHECKLIST);
    }

    @Override
    public void close() {
        finished = true;
        tables.clear();
    }
}
