/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print.docmodel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import eu.etaxonomy.cdm.io.print.render.IPrintPubDocumentInterpreter;

/**
 * Document element representing a simple rectangular table of string cells.
 *
 * <p>The first column is reserved for row labels (for example ranks). Column
 * headers describe the remaining entity columns. Data rows align with
 * {@link #getRowLabels()} and contain one cell per column header.
 */
public class PrintPubTableElement implements IPrintPubDocumentElement {

	private final String cornerHeader;
	private final List<String> columnHeaders;
	private final List<String> rowLabels;
	private final List<List<String>> data;

	public PrintPubTableElement(String cornerHeader, List<String> columnHeaders, List<String> rowLabels,
			List<List<String>> data) {
		this.cornerHeader = cornerHeader == null ? "" : cornerHeader;
		this.columnHeaders = List.copyOf(columnHeaders == null ? List.of() : columnHeaders);
		this.rowLabels = List.copyOf(rowLabels == null ? List.of() : rowLabels);
		this.data = copyData(data);
	}

	private static List<List<String>> copyData(List<List<String>> data) {
		if (data == null || data.isEmpty()) {
			return List.of();
		}
		List<List<String>> copy = new ArrayList<>(data.size());
		for (List<String> row : data) {
			copy.add(List.copyOf(row == null ? List.of() : row));
		}
		return Collections.unmodifiableList(copy);
	}

	public String getCornerHeader() {
		return cornerHeader;
	}

	public List<String> getColumnHeaders() {
		return columnHeaders;
	}

	public List<String> getRowLabels() {
		return rowLabels;
	}

	public List<List<String>> getData() {
		return data;
	}

	@Override
	public void accept(IPrintPubDocumentInterpreter interpreter) {
		interpreter.visit(this);
	}
}
