/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportResultType;
import eu.etaxonomy.cdm.io.common.IExportTempFileStore;

/**
 * Destination for checklist rows during export. All formats end as
 * {@link ExportResultType#FILE_HANDLE}. CSV/XLSX stream
 * rows; ODS still buffers rows (ODFDOM) then writes a temp file.
 *
 * @author muellera
 * @since 15.12.2026
 */
public interface ChecklistExportSink extends AutoCloseable {

    void write(ChecklistTable table, ChecklistRow row) throws Exception;

    /**
     * Writes the optional statistics sheet. Call at most once, before {@link #finish}.
     */
    void writeStatistics(ChecklistStatisticsSheet sheet) throws Exception;

    /**
     * Completes the export payload and stores it on {@code result}.
     * Safe to call once; subsequent writes must not occur.
     */
    void finish(ExportResult result) throws Exception;

    @Override
    void close() throws Exception;

    static ChecklistExportSink open(ChecklistExportConfigurator config, IExportTempFileStore tempFileStore)
            throws Exception {
        ChecklistOutputFormat format = config.getOutputFormat();
        if (format == ChecklistOutputFormat.CSV) {
            return ChecklistCsvStreamWriter.open(config, tempFileStore);
        }
        if (format == ChecklistOutputFormat.XLSX) {
            return ChecklistExcelStreamWriter.open(config, tempFileStore);
        }
        return ChecklistBufferingSink.open(config, tempFileStore);
    }
}
