/**
 * Copyright (C) 2026 EDIT
 * European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version 1.1
 * See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.io.print.render;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.PrintPubTextRole;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;
import eu.etaxonomy.cdm.io.print.util.PrintPubLayoutMetrics;

public class PrintPubDocxInterpreterTest {

    @Test
    public void sectionHeaderLevel1UsesLargeBoldFont() throws Exception {
        PrintPubDocxInterpreter interpreter = new PrintPubDocxInterpreter();
        interpreter.visit(new PrintPubSectionHeaderElement("Taxonomic Hierarchy", 1));

        String documentXml = readZipEntry(interpreter.getResultBytes(), "word/document.xml");
        String halfPoints = String.valueOf(PrintPubLayoutMetrics.sectionHeadingHalfPoints(1));
        assertTrue(documentXml.contains("Taxonomic Hierarchy"), documentXml);
        assertTrue(documentXml.contains("w:sz w:val=\"" + halfPoints + "\""), documentXml);
        assertTrue(documentXml.contains("<w:b"), documentXml);
        assertTrue(PrintPubLayoutMetrics.sectionHeadingHalfPoints(1)
                >= PrintPubLayoutMetrics.TAXON_FONT_HIGHER_HALF_POINTS);
    }

    @Test
    public void taxonNameRunsUseCentralizedFontSize() throws Exception {
        PrintPubDocxInterpreter interpreter = new PrintPubDocxInterpreter();
        interpreter.visit(new PrintPubTextRunElement(null,
                List.of(new Run(RunType.BOLD_ITALIC, "Familia")),
                PrintPubTextRole.TAXON_NAME_HIGHER));

        String documentXml = readZipEntry(interpreter.getResultBytes(), "word/document.xml");
        String halfPoints = String.valueOf(PrintPubLayoutMetrics.TAXON_FONT_HIGHER_HALF_POINTS);
        assertTrue(documentXml.contains("w:sz w:val=\"" + halfPoints + "\""), documentXml);
        assertTrue(documentXml.contains("w:szCs w:val=\"" + halfPoints + "\""), documentXml);
        assertTrue(documentXml.contains("w:ascii=\"" + PrintPubLayoutMetrics.FONT_FAMILY + "\""),
                documentXml);
    }

    @Test
    public void indentedTypeDesignationHangsContinuationFurtherRight() throws Exception {
        PrintPubDocxInterpreter interpreter = new PrintPubDocxInterpreter();
        interpreter.visit(new PrintPubTextRunElement(null,
                List.of(new Run(RunType.TEXT, "Holotype: a long type designation that wraps")),
                PrintPubTextRole.TYPE_DESIGNATION_INDENT));

        String documentXml = readZipEntry(interpreter.getResultBytes(), "word/document.xml");
        long left = PrintPubLayoutMetrics.TYPE_INDENT_LEFT_TWIPS;
        long hanging = PrintPubLayoutMetrics.TYPE_CONTINUATION_TWIPS;
        assertTrue(documentXml.contains("w:left=\"" + left + "\""), documentXml);
        assertTrue(documentXml.contains("w:hanging=\"" + hanging + "\""), documentXml);
        assertTrue(left > PrintPubLayoutMetrics.MARKER_HANGING_TWIPS);
    }

    @Test
    public void usesCompactSingleLineSpacingWithLargerGapAboveTaxa() throws Exception {
        PrintPubDocxInterpreter interpreter = new PrintPubDocxInterpreter();
        interpreter.visit(new PrintPubTextRunElement(null,
                List.of(new Run(RunType.BOLD_ITALIC, "Genus A")),
                PrintPubTextRole.TAXON_NAME_LOWER));
        interpreter.visit(new PrintPubTextRunElement(null,
                List.of(new Run(RunType.TEXT, "= Synonym a")),
                PrintPubTextRole.SYNONYM));

        String documentXml = readZipEntry(interpreter.getResultBytes(), "word/document.xml");

        // Single line spacing (240) — not Word's default ~1.15/1.5
        assertTrue(documentXml.contains("w:line=\"" + PrintPubLayoutMetrics.DOCX_SINGLE_LINE + "\""),
                documentXml);
        assertTrue(documentXml.contains("w:lineRule=\"auto\""), documentXml);

        // Taxon names keep a larger spacing before than within-taxon paragraphs
        assertTrue(documentXml.contains(
                "w:before=\"" + PrintPubLayoutMetrics.TAXON_BEFORE_LOWER_TWIPS + "\""), documentXml);
        assertTrue(documentXml.contains("w:before=\"0\""), documentXml);
        assertTrue(documentXml.contains(
                "w:after=\"" + PrintPubLayoutMetrics.CONTENT_AFTER_TWIPS + "\""), documentXml);
        assertTrue(PrintPubLayoutMetrics.TAXON_BEFORE_LOWER_TWIPS
                > PrintPubLayoutMetrics.CONTENT_AFTER_TWIPS);
    }

    @Test
    public void rendersDocxWithPageBacklink() throws Exception {

        UUID nameUuid = UUID.fromString("22222222-2222-2222-2222-222222222222");
        PrintPubDocxInterpreter interpreter = new PrintPubDocxInterpreter();

        interpreter.visit(new PrintPubSectionHeaderElement("Taxa", 1));
        interpreter.visit(new PrintPubTextRunElement(List.of(
                new Run(RunType.REFERENCE_MARK, nameUuid),
                new Run(RunType.ITALIC, "Abies alba")
        )));
        interpreter.visit(new PrintPubPageBreakElement());
        interpreter.visit(new PrintPubSectionHeaderElement("Index", 1));
        interpreter.visit(new PrintPubTextRunElement(null, List.of(
                new Run(RunType.ITALIC, "Abies alba"),
                new Run(RunType.DOT_LEADER),
                new Run(RunType.PAGE_REFERENCE, nameUuid)
        ), PrintPubTextRole.SCIENTIFIC_NAME_INDEX));

        byte[] docx = interpreter.getResultBytes();
        assertTrue(docx.length > 100);
        assertTrue(docx[0] == 'P' && docx[1] == 'K');

        String documentXml = readZipEntry(docx, "word/document.xml");
        assertTrue(documentXml.contains("Abies alba"), documentXml);
        assertTrue(documentXml.contains("PAGEREF"), documentXml);
        assertTrue(documentXml.contains("bm_" + nameUuid.toString().replace("-", "")), documentXml);
        assertTrue(documentXml.contains("footerReference") || documentXml.contains("w:footerReference"),
                documentXml);

        String footerXml = readFirstFooterXml(docx);
        assertTrue(footerXml.contains("PAGE"), footerXml);
        assertTrue(footerXml.contains("center") || footerXml.contains("JcEnumeration")
                || footerXml.contains("w:jc"), footerXml);
    }

    private static String readFirstFooterXml(byte[] docxBytes) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(docxBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entry.getName().startsWith("word/footer") && entry.getName().endsWith(".xml")) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new AssertionError("word/footer*.xml missing from DOCX");
    }

    private static String readZipEntry(byte[] docxBytes, String entryName) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(docxBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entryName.equals(entry.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new AssertionError(entryName + " missing from DOCX");
    }
}
