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
import java.util.Objects;

import eu.etaxonomy.cdm.io.print.render.IPrintPubDocumentInterpreter;

/**
 * Document element that renders its children in a multi-column section
 * (for example the scientific name index).
 */
public class PrintPubColumnSectionElement implements IPrintPubDocumentElement {

	private final int columnCount;
	private final List<IPrintPubDocumentElement> children;

	public PrintPubColumnSectionElement(int columnCount, List<? extends IPrintPubDocumentElement> children) {
		if (columnCount < 1) {
			throw new IllegalArgumentException("columnCount must be >= 1");
		}
		this.columnCount = columnCount;
		Objects.requireNonNull(children, "children must not be null");
		this.children = Collections.unmodifiableList(new ArrayList<>(children));
	}

	public int getColumnCount() {
		return columnCount;
	}

	public List<IPrintPubDocumentElement> getChildren() {
		return children;
	}

	@Override
	public void accept(IPrintPubDocumentInterpreter interpreter) {
		interpreter.visit(this);
	}
}
