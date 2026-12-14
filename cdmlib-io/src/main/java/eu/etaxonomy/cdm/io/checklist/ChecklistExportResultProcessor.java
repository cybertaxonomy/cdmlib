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
import java.util.List;
import java.util.Map;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import eu.etaxonomy.cdm.common.monitor.IProgressMonitor;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportResultType;
import eu.etaxonomy.cdm.io.common.ExportType;

/**
 * Builds the final export payload (CSV / ZIP / XLSX / ODS) from collected rows.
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

            // Ensure result wrapper matches current result type (setters may have changed it).
            if (state.getResult() == null
                    || !matchesType(state.getResult(), config.getResultType())) {
                state.setResult(ExportResult.NewInstance(config.getResultType()));
            }

            List<ChecklistTableData> tables = buildTables(config);
            ChecklistOutputFormat format = config.getOutputFormat();

            if (format == ChecklistOutputFormat.CSV) {
                writeCsv(tables, config);
            } else if (format == ChecklistOutputFormat.XLSX) {
                byte[] bytes = new ChecklistExcelWriter().write(tables, config);
                state.getResult().addExportData(bytes);
            } else if (format == ChecklistOutputFormat.ODS) {
                byte[] bytes = new ChecklistOdsWriter().write(tables, config);
                state.getResult().addExportData(bytes);
            } else {
                throw new IllegalStateException("Unsupported checklist format: " + format);
            }

            state.getResult().setExportType(ExportType.CHECKLIST);
        } catch (Exception e) {
            state.getResult().addException(e, "Failed to create checklist export result: " + e.getMessage());
            logger.error("Failed to create checklist export result", e);
            if (monitor != null) {
                monitor.warning("Failed to create checklist export result: " + e.getMessage(), e);
            }
        } finally {
            if (monitor != null) {
                monitor.worked(ticks);
            }
        }
    }

    private void writeCsv(List<ChecklistTableData> tables, ChecklistExportConfigurator config)
            throws Exception {
        ChecklistCsvWriter writer = new ChecklistCsvWriter();
        if (config.hasMultipleCsvFiles() && !config.isCreateZipFile()) {
            Map<String, byte[]> files = writer.writeTables(tables, config);
            for (Map.Entry<String, byte[]> entry : files.entrySet()) {
                state.getResult().putExportData(entry.getKey(), entry.getValue());
            }
        } else {
            byte[] bytes = writer.writeSingleBytes(tables, config);
            state.getResult().addExportData(bytes);
        }
    }

    List<ChecklistTableData> buildTables(ChecklistExportConfigurator config) {
        // Flush deferred trailing rows into the accepted stream for BELOW_TAXON_LIST.
        if (!state.getDeferredTrailingRows().isEmpty()) {
            state.getAcceptedRows().addAll(state.getDeferredTrailingRows());
            state.getDeferredTrailingRows().clear();
        }

        List<ChecklistTableData> tables = new ArrayList<>();

        if (config.needsSynonymTable()) {
            ChecklistTableData taxa = new ChecklistTableData(ChecklistTable.TAXA);
            taxa.addAll(state.getAcceptedRows());
            tables.add(taxa);

            ChecklistTableData synonyms = new ChecklistTableData(ChecklistTable.SYNONYMS);
            synonyms.addAll(state.getSynonymRows());
            tables.add(synonyms);
        } else {
            ChecklistTableData checklist = new ChecklistTableData(ChecklistTable.CHECKLIST);
            checklist.addAll(state.getAcceptedRows());
            tables.add(checklist);
        }

        if (config.needsRelatedNameTable()) {
            ChecklistTableData related = new ChecklistTableData(ChecklistTable.RELATED_NAMES);
            related.addAll(state.getRelatedNameRows());
            tables.add(related);
        }

        if (config.needsDistributionTable()) {
            ChecklistTableData distributions = new ChecklistTableData(ChecklistTable.DISTRIBUTIONS);
            distributions.addAll(state.getDistributionRows());
            tables.add(distributions);
        }

        return tables;
    }

    private boolean matchesType(ExportResult result, ExportResultType type) {
        if (result.getExportData() == null || type == null) {
            return false;
        }
        return result.getExportData().getType() == type;
    }
}
