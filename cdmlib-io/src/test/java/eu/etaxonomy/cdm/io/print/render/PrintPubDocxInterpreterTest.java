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

public class PrintPubDocxInterpreterTest {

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

        String documentXml = readDocumentXml(docx);
        assertTrue(documentXml.contains("Abies alba"), documentXml);
        assertTrue(documentXml.contains("PAGEREF"), documentXml);
        assertTrue(documentXml.contains("bm_" + nameUuid.toString().replace("-", "")), documentXml);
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
