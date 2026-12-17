/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import eu.etaxonomy.cdm.common.monitor.IProgressMonitor;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportResultType;

/**
 * Finishes the export sink (streamed CSV/XLSX or buffered ODS) into {@link ExportResult}.
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistExportResultProcessor {

    private static final Logger logger = LogManager.getLogger();

    private final ChecklistExportState state;

    public ChecklistExportResultProcessor(ChecklistExportState state) {
        this.state = state;
    }

    public void createFinalResult(IProgressMonitor monitor, int ticks) {
        try {
            ChecklistExportConfigurator config = state.getConfig();
            config.refreshResultType();

            if (state.getResult() == null
                    || !matchesType(state.getResult(), config.getResultType())) {
                state.setResult(ExportResult.NewInstance(config.getResultType()));
            }

            ChecklistExportSink sink = state.getSink();
            if (sink != null) {
                state.writeStatisticsIfNeeded();
                sink.finish(state.getResult());
            }
        } catch (Exception e) {
            if (state.getResult() != null) {
                state.getResult().addException(e, "Failed to create checklist export result: " + e.getMessage());
            }
            logger.error("Failed to create checklist export result", e);
            if (monitor != null) {
                monitor.warning("Failed to create checklist export result: " + e.getMessage(), e);
            }
        } finally {
            closeSinkQuietly();
            if (monitor != null) {
                monitor.worked(ticks);
            }
        }
    }

    private void closeSinkQuietly() {
        ChecklistExportSink sink = state.getSink();
        if (sink == null) {
            return;
        }
        try {
            sink.close();
        } catch (Exception e) {
            logger.warn("Could not close checklist export sink", e);
        }
    }

    private boolean matchesType(ExportResult result, ExportResultType type) {
        if (result.getExportData() == null || type == null) {
            return false;
        }
        return result.getExportData().getType() == type;
    }
}
