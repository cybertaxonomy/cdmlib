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
import java.util.Collections;
import java.util.List;

/**
 * Flat statistics table (header + data rows) for {@link ChecklistTable#STATISTICS}.
 *
 * @author muellera
 * @since 17.12.2026
 */
public final class ChecklistStatisticsSheet {

    private final String[] headers;
    private final List<String[]> rows;

    public ChecklistStatisticsSheet(String[] headers, List<String[]> rows) {
        this.headers = headers == null ? new String[0] : headers.clone();
        if (rows == null || rows.isEmpty()) {
            this.rows = List.of();
        } else {
            List<String[]> copy = new ArrayList<>(rows.size());
            for (String[] row : rows) {
                copy.add(row == null ? new String[0] : row.clone());
            }
            this.rows = Collections.unmodifiableList(copy);
        }
    }

    public String[] getHeaders() {
        return headers.clone();
    }

    public List<String[]> getRows() {
        return rows;
    }

    public int columnCount() {
        return headers.length;
    }
}
