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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;

/**
 * Verifies ODT backlinks for the scientific name index:
 * {@code REFERENCE_MARK} in the body and {@code PAGE_REFERENCE} in the index
 * paragraph (not as a sibling of {@code office:text}).
 */
public class PrintPubOdtInterpreterTest {

    @Test
    public void stylesXmlContainsCenteredPageNumberFooter() throws Exception {

        PrintPubOdtInterpreter interpreter = new PrintPubOdtInterpreter();
        interpreter.visit(new PrintPubTextRunElement(List.of(
                new Run(RunType.TEXT, "Sample taxon text")
        )));

        String stylesXml = readZipEntry(interpreter.getResultBytes(), "styles.xml");
        assertTrue(stylesXml.contains("<style:footer"), stylesXml);
        assertTrue(stylesXml.contains("<text:page-number"), stylesXml);
        assertTrue(stylesXml.contains("fo:text-align=\"center\"")
                || stylesXml.contains("style:text-align=\"center\""), stylesXml);
    }

    @Test
    public void characterStylesDoNotOverrideTaxonParagraphFontSize() throws Exception {

        PrintPubOdtInterpreter interpreter = new PrintPubOdtInterpreter();
        interpreter.visit(new PrintPubTextRunElement(null, List.of(
                new Run(RunType.BOLD_ITALIC, "Pinaceae"),
                new Run(RunType.TEXT, " sec. Author")
        ), PrintPubTextRunElement.PrintPubTextRole.TAXON_NAME_HIGHER));

        String contentXml = readZipEntry(interpreter.getResultBytes(), "content.xml");

        assertTrue(contentXml.contains("style:name=\"PrintPubTaxonNameHigher\""), contentXml);
        assertTrue(contentXml.contains("fo:font-size=\"18pt\""), contentXml);
        assertTrue(contentXml.contains("style:name=\"PrintPubTaxonNameIntermediate\""), contentXml);
        assertTrue(contentXml.contains("fo:font-size=\"16pt\""), contentXml);

        // Bold/italic character styles must inherit size from the paragraph
        String boldItalicStyle = extractAutomaticStyle(contentXml, "PrintPubBoldItalic");
        assertTrue(boldItalicStyle.contains("fo:font-weight=\"bold\""), boldItalicStyle);
        assertTrue(boldItalicStyle.contains("fo:font-style=\"italic\""), boldItalicStyle);
        assertTrue(!boldItalicStyle.contains("fo:font-size"),
                "PrintPubBoldItalic must not set font-size: " + boldItalicStyle);

        String boldStyle = extractAutomaticStyle(contentXml, "PrintPubBold");
        assertTrue(!boldStyle.contains("fo:font-size"),
                "PrintPubBold must not set font-size: " + boldStyle);

        String italicStyle = extractAutomaticStyle(contentXml, "PrintPubItalic");
        assertTrue(!italicStyle.contains("fo:font-size"),
                "PrintPubItalic must not set font-size: " + italicStyle);
    }

    @Test
    public void pageReferenceIsInsideParagraphWithMatchingMark() throws Exception {

        UUID nameUuid = UUID.fromString("11111111-1111-1111-1111-111111111111");

        PrintPubOdtInterpreter interpreter = new PrintPubOdtInterpreter();

        interpreter.visit(new PrintPubTextRunElement(List.of(
                new Run(RunType.REFERENCE_MARK, nameUuid),
                new Run(RunType.ITALIC, "Abies alba")
        )));

        interpreter.visit(new PrintPubTextRunElement(null, List.of(
                new Run(RunType.ITALIC, "Abies alba"),
                new Run(RunType.DOT_LEADER),
                new Run(RunType.PAGE_REFERENCE, nameUuid)
        ), PrintPubTextRunElement.PrintPubTextRole.SCIENTIFIC_NAME_INDEX));

        String contentXml = readZipEntry(interpreter.getResultBytes(), "content.xml");

        assertTrue(contentXml.contains("text:reference-mark"), contentXml);
        assertTrue(contentXml.contains("text:name=\"" + nameUuid + "\""), contentXml);
        assertTrue(contentXml.contains("text:reference-ref"), contentXml);
        assertTrue(contentXml.contains("text:ref-name=\"" + nameUuid + "\""), contentXml);
        assertTrue(contentXml.contains("text:reference-format=\"page\""), contentXml);
        assertTrue(contentXml.contains("<text:tab"), contentXml);
        assertTrue(contentXml.contains("text:c=\"2\""), contentXml);

        // reference-ref must be nested in a paragraph, not a direct child of office:text
        int officeText = contentXml.indexOf("<office:text");
        int officeTextClose = contentXml.indexOf(">", officeText);
        String afterOfficeTextOpen = contentXml.substring(officeTextClose + 1);
        // strip nested content roughly: first child tags of office:text should not start with reference-ref
        String trimmed = afterOfficeTextOpen.trim();
        assertTrue(!trimmed.startsWith("<text:reference-ref"),
                "PAGE_REFERENCE must not be appended to office:text root: " + trimmed.substring(0, Math.min(120, trimmed.length())));

        int refIdx = contentXml.indexOf("<text:reference-ref");
        assertTrue(refIdx > 0, contentXml);
        int lastPBeforeRef = contentXml.lastIndexOf("<text:p", refIdx);
        int lastPCloseBeforeRef = contentXml.lastIndexOf("</text:p>", refIdx);
        assertTrue(lastPBeforeRef > lastPCloseBeforeRef,
                "text:reference-ref must be inside an open text:p");
        assertNotNull(contentXml.substring(refIdx, contentXml.indexOf(">", refIdx) + 1));
        assertEquals("1", extractReferenceRefText(contentXml, refIdx));
    }

    @Test
    public void multiplePageReferencesResolveToDistinctMarks() throws Exception {

        UUID anchor1 = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID anchor2 = UUID.fromString("22222222-2222-2222-2222-222222222222");

        PrintPubOdtInterpreter interpreter = new PrintPubOdtInterpreter();

        interpreter.visit(new PrintPubTextRunElement(List.of(
                new Run(RunType.REFERENCE_MARK, anchor1),
                new Run(RunType.ITALIC, "Abies balsamea")
        )));
        interpreter.visit(new PrintPubTextRunElement(List.of(
                new Run(RunType.REFERENCE_MARK, anchor2),
                new Run(RunType.ITALIC, "Abies balsamea")
        )));
        interpreter.visit(new PrintPubTextRunElement(null, List.of(
                new Run(RunType.ITALIC, "Abies balsamea"),
                new Run(RunType.DOT_LEADER),
                new Run(RunType.PAGE_REFERENCE, anchor1),
                new Run(RunType.TEXT, ", "),
                new Run(RunType.PAGE_REFERENCE, anchor2)
        ), PrintPubTextRunElement.PrintPubTextRole.SCIENTIFIC_NAME_INDEX));

        String contentXml = readZipEntry(interpreter.getResultBytes(), "content.xml");

        assertTrue(contentXml.contains("text:name=\"" + anchor1 + "\""), contentXml);
        assertTrue(contentXml.contains("text:name=\"" + anchor2 + "\""), contentXml);
        assertTrue(contentXml.contains("text:ref-name=\"" + anchor1 + "\""), contentXml);
        assertTrue(contentXml.contains("text:ref-name=\"" + anchor2 + "\""), contentXml);
        assertEquals(2, contentXml.split("<text:reference-ref", -1).length - 1);
    }

    private static String extractReferenceRefText(String xml, int refIdx) {
        int openEnd = xml.indexOf('>', refIdx);
        int close = xml.indexOf("</text:reference-ref>", openEnd);
        return xml.substring(openEnd + 1, close);
    }

    private static String extractAutomaticStyle(String contentXml, String styleName) {
        String marker = "style:name=\"" + styleName + "\"";
        int nameIdx = contentXml.indexOf(marker);
        assertTrue(nameIdx > 0, "missing style " + styleName + " in " + contentXml);
        int styleStart = contentXml.lastIndexOf("<style:style", nameIdx);
        int styleEnd = contentXml.indexOf("</style:style>", nameIdx);
        assertTrue(styleStart >= 0 && styleEnd > styleStart, contentXml);
        return contentXml.substring(styleStart, styleEnd + "</style:style>".length());
    }

    private static String readZipEntry(byte[] odtBytes, String entryName) throws Exception {
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(odtBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                if (entryName.equals(entry.getName())) {
                    return new String(zis.readAllBytes(), StandardCharsets.UTF_8);
                }
            }
        }
        throw new AssertionError(entryName + " missing from ODT");
    }
}
