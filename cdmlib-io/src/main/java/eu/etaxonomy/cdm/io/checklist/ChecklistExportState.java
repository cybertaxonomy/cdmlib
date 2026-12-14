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

import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.out.TaxonNodeFilterExportStateBase;

/**
 * State for {@link ChecklistClassificationExport}.
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistExportState
        extends TaxonNodeFilterExportStateBase<ChecklistExportConfigurator, ChecklistExportState> {

    private final List<ChecklistRow> acceptedRows = new ArrayList<>();
    private final List<ChecklistRow> synonymRows = new ArrayList<>();
    private final List<ChecklistRow> relatedNameRows = new ArrayList<>();

    /** Synonym/related rows postponed until after the accepted list (BELOW_TAXON_LIST). */
    private final List<ChecklistRow> deferredTrailingRows = new ArrayList<>();

    private final ChecklistExportResultProcessor processor;

    public ChecklistExportState(ChecklistExportConfigurator config) {
        super(config);
        setResult(ExportResult.NewInstance(config.getResultType()));
        this.processor = new ChecklistExportResultProcessor(this);
    }

    public ChecklistExportResultProcessor getProcessor() {
        return processor;
    }

    public List<ChecklistRow> getAcceptedRows() {
        return acceptedRows;
    }

    public List<ChecklistRow> getSynonymRows() {
        return synonymRows;
    }

    public List<ChecklistRow> getRelatedNameRows() {
        return relatedNameRows;
    }

    public List<ChecklistRow> getDeferredTrailingRows() {
        return deferredTrailingRows;
    }

    public void addAccepted(ChecklistRow row) {
        if (row != null) {
            acceptedRows.add(row);
        }
    }

    public void addSynonym(ChecklistRow row) {
        if (row != null) {
            synonymRows.add(row);
        }
    }

    public void addRelatedName(ChecklistRow row) {
        if (row != null) {
            relatedNameRows.add(row);
        }
    }

    public void addDeferredTrailing(List<ChecklistRow> rows) {
        if (rows != null) {
            deferredTrailingRows.addAll(rows);
        }
    }
}
