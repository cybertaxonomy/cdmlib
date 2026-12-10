/**
 * Copyright (C) 2026 EDIT
 * European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version 1.1
 * See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.io.print.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;

import eu.etaxonomy.cdm.common.monitor.NullProgressMonitor;
import eu.etaxonomy.cdm.io.common.ExportResult;
import eu.etaxonomy.cdm.io.common.ExportType;
import eu.etaxonomy.cdm.io.print.PrintPubExportConfigurator;
import eu.etaxonomy.cdm.io.print.PrintPubExportState;
import eu.etaxonomy.cdm.io.print.PrintPubOutputFormat;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubColumnSectionElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubLabeledTextElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubParagraphElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.PrintPubTextRole;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;

/**
 * PDF roundtrip tests for the Print/Publication rendering layer (analogous to
 * ODT #10999).
 * <p>
 * Builds a known {@link eu.etaxonomy.cdm.io.print.model.PrintPubDocumentModel},
 * renders it via {@link PrintPubExportResultProcessor} /
 * {@link PrintPubPdfInterpreter}, reopens the PDF, and checks headings, taxon
 * names, labels, page structure, and index backlinks — independently of mapper
 * and document-builder logic.
 */
public class PrintPubPdfRoundtripTest {

    private static final UUID NAME_UUID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Test
    public void knownDocumentModelRoundtripsToValidPdf() throws Exception {

        PrintPubExportState state = newState();
        PrintPubExportResultProcessor processor = state.getProcessor();

        processor.add(new PrintPubSectionHeaderElement("Flora Test", 1));
        processor.add(new PrintPubParagraphElement("Total Taxa: 1"));
        processor.add(new PrintPubPageBreakElement());
        processor.add(new PrintPubSectionHeaderElement("Taxonomic Hierarchy", 1));
        processor.add(new PrintPubTextRunElement(null, List.of(
                new Run(RunType.REFERENCE_MARK, NAME_UUID),
                new Run(RunType.BOLD_ITALIC, "Abies alba"),
                new Run(RunType.BOLD, " Mill.")), PrintPubTextRole.TAXON_NAME_LOWER));
        processor.add(new PrintPubTextRunElement(null, List.of(
                new Run(RunType.TEXT, "= "),
                new Run(RunType.ITALIC, "Pinus balsamea")), PrintPubTextRole.SYNONYM));
        processor.add(new PrintPubLabeledTextElement("Distribution", "Europe"));
        processor.add(new PrintPubTextRunElement("Habitat", List.of(
                new Run(RunType.TEXT, "montane forests"),
                new Run(RunType.BOLD, " important")), PrintPubTextRole.FACT_GROUP));
        processor.add(new PrintPubPageBreakElement());
        processor.add(new PrintPubSectionHeaderElement("Index to Scientific Names", 1));
        processor.add(new PrintPubColumnSectionElement(2, List.of(
                new PrintPubTextRunElement(null, List.of(
                        new Run(RunType.ITALIC, "Abies alba"),
                        new Run(RunType.DOT_LEADER),
                        new Run(RunType.PAGE_REFERENCE, NAME_UUID)),
                        PrintPubTextRole.SCIENTIFIC_NAME_INDEX))));

        assertFalse(state.getDocumentModel().isEmpty());

        processor.createFinalResult(new NullProgressMonitor(), 5);

        ExportResult result = state.getResult();
        assertEquals(0, result.getExceptions().size(), () -> result.createReport().toString());
        assertEquals(ExportType.PRINT_PUBLICATION, result.getExportType());

        byte[] pdfBytes = (byte[]) result.getExportData().getExportData();
        assertNotNull(pdfBytes);
        assertTrue(pdfBytes.length > 100);
        assertEquals('%', (char) pdfBytes[0]);
        assertEquals('P', (char) pdfBytes[1]);
        assertEquals('D', (char) pdfBytes[2]);
        assertEquals('F', (char) pdfBytes[3]);

        // Reopen as PDF (true roundtrip)
        PdfReader reader = new PdfReader(pdfBytes);
        try {
            assertEquals(3, reader.getNumberOfPages(), "header / taxa / index pages");

            String page1 = PdfTextExtractor.getTextFromPage(reader, 1);
            String page2 = PdfTextExtractor.getTextFromPage(reader, 2);
            String page3 = PdfTextExtractor.getTextFromPage(reader, 3);

            // Section structure across pages
            assertTrue(page1.contains("Flora Test"), page1);
            assertTrue(page1.contains("Total Taxa: 1"), page1);

            assertTrue(page2.contains("Taxonomic Hierarchy"), page2);
            assertTrue(page2.contains("Abies alba"), page2);
            assertTrue(page2.contains("Mill."), page2);
            assertTrue(page2.contains("Pinus balsamea"), page2);
            assertTrue(page2.contains("Distribution: Europe") || (page2.contains("Distribution:") && page2.contains("Europe")),
                    page2);
            assertTrue(page2.contains("Habitat:"), page2);
            assertTrue(page2.contains("montane forests"), page2);

            assertTrue(page3.contains("Index to Scientific Names"), page3);
            assertTrue(page3.contains("Abies alba"), page3);
            // page backlink should resolve to the taxon page (2)
            assertTrue(page3.contains("2"), page3);

            HashMap<?, ?> destinations = reader.getNamedDestination(true);
            assertNotNull(destinations);
            assertTrue(destinations.containsKey(NAME_UUID.toString()),
                    "Named destination for REFERENCE_MARK missing: " + destinations.keySet());
        } finally {
            reader.close();
        }
    }

    @Test
    public void emptyDocumentModelYieldsWarningWithoutExportBytes() {

        PrintPubExportState state = newState();
        assertTrue(state.getDocumentModel().isEmpty());

        state.getProcessor().createFinalResult(new NullProgressMonitor(), 5);

        ExportResult result = state.getResult();
        assertEquals(0, result.getExceptions().size(), () -> result.createReport().toString());
        assertTrue(result.getWarnings().size() >= 1, () -> result.createReport().toString());
        assertTrue(result.getWarnings().iterator().next().getMessage().toLowerCase().contains("empty"),
                () -> result.createReport().toString());

        if (result.getExportData() != null) {
            assertTrue(result.getExportData().getExportData() == null
                    || (result.getExportData().getExportData() instanceof byte[] bytes && bytes.length == 0));
        }
    }

    @Test
    public void documentModelRenderInvokesInterpreterForEachElement() throws Exception {

        PrintPubExportState state = newState();
        state.getProcessor().add(new PrintPubSectionHeaderElement("Only Header", 2));
        state.getProcessor().add(new PrintPubParagraphElement("Body line"));

        PrintPubPdfInterpreter interpreter = new PrintPubPdfInterpreter();
        state.getDocumentModel().render(interpreter);

        byte[] pdfBytes = interpreter.getResultBytes();
        PdfReader reader = new PdfReader(pdfBytes);
        try {
            assertEquals(1, reader.getNumberOfPages());
            String text = PdfTextExtractor.getTextFromPage(reader, 1);
            assertTrue(text.contains("Only Header"), text);
            assertTrue(text.contains("Body line"), text);
        } finally {
            reader.close();
        }
    }

    private static PrintPubExportState newState() {
        PrintPubExportConfigurator config = PrintPubExportConfigurator.NewInstance();
        config.setOutputFormat(PrintPubOutputFormat.PDF);
        return new PrintPubExportState(config);
    }
}
