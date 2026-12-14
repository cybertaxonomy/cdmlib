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

/**
 * Named table of checklist rows ready for serialization.
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistTableData {

    private final ChecklistTable table;
    private final List<ChecklistRow> rows = new ArrayList<>();

    public ChecklistTableData(ChecklistTable table) {
        this.table = table;
    }

    public ChecklistTable getTable() {
        return table;
    }

    public List<ChecklistRow> getRows() {
        return rows;
    }

    public void add(ChecklistRow row) {
        if (row != null) {
            rows.add(row);
        }
    }

    public void addAll(List<ChecklistRow> moreRows) {
        if (moreRows != null) {
            rows.addAll(moreRows);
        }
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }
}
