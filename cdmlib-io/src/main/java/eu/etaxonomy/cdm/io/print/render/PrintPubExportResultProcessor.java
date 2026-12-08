/**
* Copyright (C) 2025 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print.render;

import eu.etaxonomy.cdm.common.monitor.IProgressMonitor;
import eu.etaxonomy.cdm.io.common.ExportType;
import eu.etaxonomy.cdm.io.print.PrintPubExportState;
import eu.etaxonomy.cdm.io.print.PrintPubOutputFormat;
import eu.etaxonomy.cdm.io.print.docmodel.IPrintPubDocumentElement;
import eu.etaxonomy.cdm.model.common.ICdmBase;

/**
 * Acts as the bridge between the extraction logic and the Document Model.
 * Unlike the CSV version, this does NOT handle text formatting or buffering.
 * * @author veldmap97
 *
 * @date Dec 2, 2025
 */
public class PrintPubExportResultProcessor {

	private PrintPubExportState state;

	public PrintPubExportResultProcessor(PrintPubExportState state) {
		this.state = state;
	}

	public void add(IPrintPubDocumentElement element) {
		state.getDocumentModel().add(element);
	}

	public void add(ICdmBase cdmBase, IPrintPubDocumentElement element) {
		if (state.hasPrinted(cdmBase.getUuid())) {
			return;
		}

		state.markAsPrinted(cdmBase.getUuid());
		state.getDocumentModel().add(element);
	}

	public void createFinalResult(IProgressMonitor monitor, int renderTicks) {
		if (state.getDocumentModel().isEmpty()) {
			state.getResult().addWarning("Document Model is empty. No data exported.");
			return;
		}

		try {
			monitor.subTask("Rendering document model");
			IPrintPubDocumentInterpreter interpreter = createInterpreter();
			state.getDocumentModel().render(interpreter);
			monitor.worked(renderTicks);

			byte[] data = interpreter.getResultBytes();

			state.getResult().addExportData(data);
			state.getResult().setExportType(ExportType.PRINT_PUBLICATION);

		} catch (Exception e) {
			state.getResult().addException(e, "Error rendering/writing document: " + e.getMessage());
		}
	}

	private IPrintPubDocumentInterpreter createInterpreter() throws Exception {
		PrintPubOutputFormat format = state.getConfig().getOutputFormat();
		if (format == PrintPubOutputFormat.PDF) {
			return new PrintPubPdfInterpreter();
		}
		if (format == PrintPubOutputFormat.DOCX) {
			return new PrintPubDocxInterpreter();
		}
		return new PrintPubOdtInterpreter();
	}
}