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
 * DOCX roundtrip tests for the Print/Publication rendering layer.
 */
public class PrintPubDocxRoundtripTest {

    private static final UUID NAME_UUID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Test
    public void knownDocumentModelRoundtripsToValidDocx() throws Exception {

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

        byte[] docxBytes = (byte[]) result.getExportData().getExportData();
        assertNotNull(docxBytes);
        assertTrue(docxBytes.length > 100);
        assertEquals('P', docxBytes[0]);
        assertEquals('K', docxBytes[1]);

        String documentXml = readDocumentXml(docxBytes);
        assertTrue(documentXml.contains("Flora Test"), documentXml);
        assertTrue(documentXml.contains("Taxonomic Hierarchy"), documentXml);
        assertTrue(documentXml.contains("Abies alba"), documentXml);
        assertTrue(documentXml.contains("Pinus balsamea"), documentXml);
        assertTrue(documentXml.contains("Distribution"), documentXml);
        assertTrue(documentXml.contains("Europe"), documentXml);
        assertTrue(documentXml.contains("Index to Scientific Names"), documentXml);
        assertTrue(documentXml.contains("w:bookmarkStart") || documentXml.contains("bookmarkStart"), documentXml);
        assertTrue(documentXml.contains("PAGEREF"), documentXml);
        assertTrue(documentXml.contains("bm_" + NAME_UUID.toString().replace("-", "")), documentXml);
    }

    private static PrintPubExportState newState() {
        PrintPubExportConfigurator config = PrintPubExportConfigurator.NewInstance();
        config.setOutputFormat(PrintPubOutputFormat.DOCX);
        return new PrintPubExportState(config);
    }

    private static String readDocumentXml(byte[] docxBytes) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(docxBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if ("word/document.xml".equals(entry.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new AssertionError("word/document.xml missing from DOCX");
    }
}
