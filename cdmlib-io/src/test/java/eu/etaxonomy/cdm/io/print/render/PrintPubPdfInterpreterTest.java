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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;

import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;

public class PrintPubPdfInterpreterTest {

    @Test
    public void rendersPdfWithPageBacklink() throws Exception {

        UUID nameUuid = UUID.fromString("22222222-2222-2222-2222-222222222222");
        PrintPubPdfInterpreter interpreter = new PrintPubPdfInterpreter();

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
        ), PrintPubTextRunElement.PrintPubTextRole.SCIENTIFIC_NAME_INDEX));

        byte[] pdf = interpreter.getResultBytes();
        assertTrue(pdf.length > 100);
        assertTrue(pdf[0] == '%' && pdf[1] == 'P' && pdf[2] == 'D' && pdf[3] == 'F');

        PdfReader reader = new PdfReader(pdf);
        try {
            assertEquals(2, reader.getNumberOfPages());
            String page1 = PdfTextExtractor.getTextFromPage(reader, 1);
            String page2 = PdfTextExtractor.getTextFromPage(reader, 2);
            assertTrue(page1.contains("1"), page1);
            assertTrue(page2.contains("2"), page2);
        } finally {
            reader.close();
        }
    }
}
