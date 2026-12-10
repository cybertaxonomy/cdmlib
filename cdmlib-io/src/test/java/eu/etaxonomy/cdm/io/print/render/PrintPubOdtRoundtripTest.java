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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;
import org.odftoolkit.odfdom.doc.OdfTextDocument;
import org.odftoolkit.odfdom.dom.OdfContentDom;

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
 * ODT roundtrip tests for the Print/Publication rendering layer (#10999).
 * <p>
 * Builds a known {@link eu.etaxonomy.cdm.io.print.model.PrintPubDocumentModel},
 * renders it via {@link PrintPubExportResultProcessor} /
 * {@link PrintPubOdtInterpreter}, reopens the ODT, and checks headings, taxon
 * names, labels, bold/italic styles, and page/section structure — independently
 * of mapper and document-builder logic.
 */
public class PrintPubOdtRoundtripTest {

    private static final UUID NAME_UUID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Test
    public void knownDocumentModelRoundtripsToValidOdt() throws Exception {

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

        byte[] odtBytes = (byte[]) result.getExportData().getExportData();
        assertNotNull(odtBytes);
        assertTrue(odtBytes.length > 100);
        assertEquals('P', odtBytes[0]);
        assertEquals('K', odtBytes[1]);

        // Reopen as ODT (true roundtrip)
        try (OdfTextDocument reopened = OdfTextDocument.loadDocument(new ByteArrayInputStream(odtBytes))) {
            assertNotNull(reopened);
            OdfContentDom contentDom = reopened.getContentDom();
            assertNotNull(contentDom.getElementsByTagName("office:text").item(0));
        }

        String contentXml = readContentXml(odtBytes);

        // Section / heading structure (ODFDOM may serialize outline-level without text: prefix)
        assertTrue(contentXml.contains("outline-level=\"1\""), contentXml);
        assertTrue(contentXml.contains("Flora Test"), contentXml);
        assertTrue(contentXml.contains("Taxonomic Hierarchy"), contentXml);
        assertTrue(contentXml.contains("Index to Scientific Names"), contentXml);
        assertTrue(contentXml.contains("PrintPubHeading1"), contentXml);

        // Page breaks
        assertTrue(contentXml.contains("PrintPubPageBreak"), contentXml);

        // Taxon name + styles
        assertTrue(contentXml.contains("PrintPubTaxonNameLower"), contentXml);
        assertTrue(contentXml.contains("PrintPubBoldItalic"), contentXml);
        assertTrue(contentXml.contains("Abies alba"), contentXml);
        assertTrue(contentXml.contains(" Mill."), contentXml);

        // Synonym italic
        assertTrue(contentXml.contains("PrintPubSynonym"), contentXml);
        assertTrue(contentXml.contains("PrintPubItalic"), contentXml);
        assertTrue(contentXml.contains("Pinus balsamea"), contentXml);

        // Labeled text / fact label (bold)
        assertTrue(contentXml.contains("Distribution: "), contentXml);
        assertTrue(contentXml.contains("Europe"), contentXml);
        assertTrue(contentXml.contains("Habitat: "), contentXml);
        assertTrue(contentXml.contains("montane forests"), contentXml);
        assertTrue(contentXml.contains("PrintPubBold"), contentXml);

        // Index: two-column section, dotted leaders, page backlink
        assertTrue(contentXml.contains("text:section"), contentXml);
        assertTrue(contentXml.contains("fo:column-count=\"2\"") || contentXml.contains("column-count=\"2\""),
                contentXml);
        assertTrue(contentXml.contains("<text:tab"), contentXml);
        assertTrue(contentXml.contains("leader-text=\".\"") || contentXml.contains("style:leader-text=\".\""),
                contentXml);
        assertTrue(contentXml.contains("text:reference-mark"), contentXml);
        assertTrue(contentXml.contains("text:name=\"" + NAME_UUID + "\""), contentXml);
        assertTrue(contentXml.contains("text:reference-ref"), contentXml);
        assertTrue(contentXml.contains("text:ref-name=\"" + NAME_UUID + "\""), contentXml);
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

        PrintPubOdtInterpreter interpreter = new PrintPubOdtInterpreter();
        state.getDocumentModel().render(interpreter);

        String contentXml = readContentXml(interpreter.getResultBytes());
        assertTrue(contentXml.contains("outline-level=\"2\""), contentXml);
        assertTrue(contentXml.contains("Only Header"), contentXml);
        assertTrue(contentXml.contains("Body line"), contentXml);
        assertTrue(contentXml.contains("PrintPubHeading2"), contentXml);
        assertTrue(contentXml.contains("PrintPubBody"), contentXml);
    }

    private static PrintPubExportState newState() {
        PrintPubExportConfigurator config = PrintPubExportConfigurator.NewInstance();
        config.setOutputFormat(PrintPubOutputFormat.ODT);
        return new PrintPubExportState(config);
    }

    private static String readContentXml(byte[] odtBytes) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(odtBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("content.xml".equals(entry.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new AssertionError("content.xml missing from ODT");
    }
}
