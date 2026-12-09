/**
 * Copyright (C) 2026 EDIT
 * European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version 1.1
 * See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.io.print.render;

import java.io.ByteArrayOutputStream;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.docx4j.jaxb.Context;
import org.docx4j.openpackaging.packages.WordprocessingMLPackage;
import org.docx4j.openpackaging.parts.WordprocessingML.FooterPart;
import org.docx4j.openpackaging.parts.WordprocessingML.MainDocumentPart;
import org.docx4j.relationships.Relationship;
import org.docx4j.wml.Body;
import org.docx4j.wml.BooleanDefaultTrue;
import org.docx4j.wml.Br;
import org.docx4j.wml.CTBookmark;
import org.docx4j.wml.CTMarkupRange;
import org.docx4j.wml.CTTabStop;
import org.docx4j.wml.Document;
import org.docx4j.wml.FldChar;
import org.docx4j.wml.FooterReference;
import org.docx4j.wml.Ftr;
import org.docx4j.wml.HdrFtrRef;
import org.docx4j.wml.HpsMeasure;
import org.docx4j.wml.Jc;
import org.docx4j.wml.JcEnumeration;
import org.docx4j.wml.ObjectFactory;
import org.docx4j.wml.P;
import org.docx4j.wml.PPr;
import org.docx4j.wml.PPrBase.Ind;
import org.docx4j.wml.PPrBase.PStyle;
import org.docx4j.wml.PPrBase.Spacing;
import org.docx4j.wml.R;
import org.docx4j.wml.RFonts;
import org.docx4j.wml.RPr;
import org.docx4j.wml.STBrType;
import org.docx4j.wml.STFldCharType;
import org.docx4j.wml.STLineSpacingRule;
import org.docx4j.wml.STTabJc;
import org.docx4j.wml.STTabTlc;
import org.docx4j.wml.SectPr;
import org.docx4j.wml.Tabs;
import org.docx4j.wml.Tbl;
import org.docx4j.wml.TblPr;
import org.docx4j.wml.TblWidth;
import org.docx4j.wml.Tc;
import org.docx4j.wml.TcPr;
import org.docx4j.wml.Text;
import org.docx4j.wml.Tr;

import eu.etaxonomy.cdm.io.print.docmodel.IPrintPubDocumentElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubColumnSectionElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubLabeledTextElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubParagraphElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTableElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.PrintPubTextRole;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;
import eu.etaxonomy.cdm.io.print.util.PrintPubLayoutMetrics;

/**
 * Document interpreter rendering Print/Publication output as DOCX via docx4j.
 *
 * Page backlinks use Word bookmarks ({@link RunType#REFERENCE_MARK}) and
 * {@code PAGEREF} fields ({@link RunType#PAGE_REFERENCE}).
 */
public class PrintPubDocxInterpreter implements IPrintPubDocumentInterpreter {

    private static final long INDEX_TAB_POS_TWIPS = 4536L; // ~8 cm
    private static final long HANGING_INDENT_TWIPS = 567L; // ~1 cm (bibliography)
    private static final long SMALL_HANGING_TWIPS = 284L; // ~0.5 cm

    private final ObjectFactory factory = Context.getWmlObjectFactory();
    private final WordprocessingMLPackage wordPackage;
    private final MainDocumentPart mainDocumentPart;

    /** Current list that receives newly created block-level content. */
    private List<Object> contentTarget;

    private long bookmarkIdSequence = 1;

    public PrintPubDocxInterpreter() throws Exception {
        this.wordPackage = WordprocessingMLPackage.createPackage();
        this.mainDocumentPart = wordPackage.getMainDocumentPart();
        this.contentTarget = mainDocumentPart.getContent();
        ensurePageNumberFooter();
    }

    /**
     * Adds a centered Word {@code PAGE} field to the default section footer.
     */
    private void ensurePageNumberFooter() throws Exception {
        FooterPart footerPart = new FooterPart();
        Ftr footer = factory.createFtr();
        P paragraph = factory.createP();
        PPr pPr = factory.createPPr();
        Jc jc = factory.createJc();
        jc.setVal(JcEnumeration.CENTER);
        pPr.setJc(jc);
        paragraph.setPPr(pPr);
        addPageField(paragraph);
        footer.getContent().add(paragraph);
        footerPart.setJaxbElement(footer);

        Relationship relationship = mainDocumentPart.addTargetPart(footerPart);
        Document wmlDocument = mainDocumentPart.getContents();
        Body body = wmlDocument.getBody();
        SectPr sectPr = body.getSectPr();
        if (sectPr == null) {
            sectPr = factory.createSectPr();
            body.setSectPr(sectPr);
        }
        FooterReference footerReference = factory.createFooterReference();
        footerReference.setId(relationship.getId());
        footerReference.setType(HdrFtrRef.DEFAULT);
        sectPr.getEGHdrFtrReferences().add(footerReference);
    }

    private void addPageField(P paragraph) {
        paragraph.getContent().add(fldCharRun(STFldCharType.BEGIN));
        paragraph.getContent().add(instrTextRun(" PAGE "));
        paragraph.getContent().add(fldCharRun(STFldCharType.SEPARATE));
        paragraph.getContent().add(textRun("1", false, false, null));
        paragraph.getContent().add(fldCharRun(STFldCharType.END));
    }

    @Override
    public void visit(IPrintPubDocumentElement element) {
        if (element instanceof PrintPubSectionHeaderElement) {
            renderSectionHeader((PrintPubSectionHeaderElement) element);
        } else if (element instanceof PrintPubParagraphElement) {
            renderParagraph((PrintPubParagraphElement) element);
        } else if (element instanceof PrintPubLabeledTextElement) {
            renderLabeledText((PrintPubLabeledTextElement) element);
        } else if (element instanceof PrintPubPageBreakElement) {
            renderPageBreak();
        } else if (element instanceof PrintPubTextRunElement) {
            renderTextRun((PrintPubTextRunElement) element);
        } else if (element instanceof PrintPubTableElement) {
            renderTable((PrintPubTableElement) element);
        } else if (element instanceof PrintPubColumnSectionElement) {
            renderColumnSection((PrintPubColumnSectionElement) element);
        }
    }

    private void renderSectionHeader(PrintPubSectionHeaderElement header) {
        int level = Math.max(1, Math.min(6, header.getLevel()));
        P paragraph = factory.createP();
        paragraph.setPPr(pStyle("Heading" + level));
        // Explicit size/bold: textRun always sets w:sz, which would otherwise
        // force body 12pt over Word's Heading style (ODT/PDF use 20pt for H1).
        paragraph.getContent().add(textRun(header.getTitle() == null ? "" : header.getTitle(), true, false,
                PrintPubLayoutMetrics.sectionHeadingHalfPoints(level)));
        contentTarget.add(paragraph);
    }

    private void renderParagraph(PrintPubParagraphElement para) {
        P paragraph = factory.createP();
        PPr pPr = withContentSpacing(null, 0L);
        if (para.isIndented()) {
            withLeftIndent(pPr, HANGING_INDENT_TWIPS * 4 / 5);
        }
        paragraph.setPPr(pPr);
        paragraph.getContent().add(textRun(para.getText() == null ? "" : para.getText(), false, false, null));
        contentTarget.add(paragraph);
    }

    private void renderLabeledText(PrintPubLabeledTextElement labeled) {
        P paragraph = factory.createP();
        paragraph.setPPr(withContentSpacing(null, 0L));
        String label = labeled.getLabel() == null ? "" : labeled.getLabel();
        String text = labeled.getText() == null ? "" : labeled.getText();
        paragraph.getContent().add(textRun(label + ": ", true, false, null));
        paragraph.getContent().add(textRun(text, false, false, null));
        contentTarget.add(paragraph);
    }

    private void renderPageBreak() {
        P paragraph = factory.createP();
        R run = factory.createR();
        Br br = factory.createBr();
        br.setType(STBrType.PAGE);
        run.getContent().add(br);
        paragraph.getContent().add(run);
        contentTarget.add(paragraph);
    }

    private void renderTextRun(PrintPubTextRunElement element) {
        contentTarget.add(buildTextRunParagraph(element));
    }

    private P buildTextRunParagraph(PrintPubTextRunElement element) {
        P paragraph = factory.createP();
        paragraph.setPPr(pPrForRole(element.getRole()));
        int fontSizeHalfPoints = fontSizeHalfPointsForRole(element.getRole());

        if (element.getLabel() != null) {
            paragraph.getContent().add(textRun(element.getLabel() + ": ", true, false, fontSizeHalfPoints));
        }

        for (Run run : element.getRuns()) {
            if (run.type == RunType.LINE_BREAK) {
                R r = factory.createR();
                r.getContent().add(factory.createBr());
                paragraph.getContent().add(r);
                continue;
            }
            if (run.type == RunType.DOT_LEADER) {
                paragraph.getContent().add(textRun("  ", false, false, fontSizeHalfPoints));
                paragraph.getContent().add(tabRun());
                paragraph.getContent().add(textRun("  ", false, false, fontSizeHalfPoints));
                continue;
            }
            if (run.type == RunType.REFERENCE_MARK) {
                if (run.uuid != null) {
                    addBookmark(paragraph, run.uuid);
                }
                continue;
            }
            if (run.type == RunType.PAGE_REFERENCE) {
                if (run.uuid != null) {
                    addPageRefField(paragraph, run.uuid);
                }
                continue;
            }

            boolean bold = run.type == RunType.BOLD || run.type == RunType.BOLD_ITALIC;
            boolean italic = run.type == RunType.ITALIC || run.type == RunType.BOLD_ITALIC
                    || run.type == RunType.CDM_REFERENCE;
            paragraph.getContent().add(textRun(run.text == null ? "" : run.text, bold, italic, fontSizeHalfPoints));
        }
        return paragraph;
    }

    private static int fontSizeHalfPointsForRole(PrintPubTextRole role) {
        if (role == null) {
            return PrintPubLayoutMetrics.BODY_FONT_HALF_POINTS;
        }
        return switch (role) {
        case TAXON_NAME_HIGHER -> PrintPubLayoutMetrics.TAXON_FONT_HIGHER_HALF_POINTS;
        case TAXON_NAME_INTERMEDIATE -> PrintPubLayoutMetrics.TAXON_FONT_INTERMEDIATE_HALF_POINTS;
        case TAXON_NAME_LOWER -> PrintPubLayoutMetrics.TAXON_FONT_LOWER_HALF_POINTS;
        default -> PrintPubLayoutMetrics.BODY_FONT_HALF_POINTS;
        };
    }

    private void renderTable(PrintPubTableElement tableElement) {
        List<String> columnHeaders = tableElement.getColumnHeaders();
        List<String> rowLabels = tableElement.getRowLabels();
        List<List<String>> data = tableElement.getData();
        int columns = columnHeaders.size() + 1;

        Tbl table = factory.createTbl();
        table.setTblPr(borderlessTablePr());

        Tr headerRow = factory.createTr();
        headerRow.getContent().add(tableCell(tableElement.getCornerHeader(), true, false));
        for (String header : columnHeaders) {
            headerRow.getContent().add(tableCell(header, true, false));
        }
        table.getContent().add(headerRow);

        for (int i = 0; i < rowLabels.size(); i++) {
            boolean totalRow = i == rowLabels.size() - 1;
            Tr row = factory.createTr();
            row.getContent().add(tableCell(rowLabels.get(i), totalRow, false));
            List<String> values = i < data.size() ? data.get(i) : List.of();
            for (int j = 0; j < columnHeaders.size(); j++) {
                String value = j < values.size() && values.get(j) != null ? values.get(j) : "";
                row.getContent().add(tableCell(value, totalRow, true));
            }
            table.getContent().add(row);
        }
        contentTarget.add(table);
        // Word requires a paragraph after a table in some contexts
        contentTarget.add(factory.createP());
    }

    private void renderColumnSection(PrintPubColumnSectionElement section) {
        List<P> paragraphs = new ArrayList<>();
        for (IPrintPubDocumentElement child : section.getChildren()) {
            if (child instanceof PrintPubTextRunElement textRun) {
                paragraphs.add(buildTextRunParagraph(textRun));
            }
        }
        if (paragraphs.isEmpty()) {
            return;
        }

        int columns = Math.max(1, section.getColumnCount());
        if (columns == 1) {
            contentTarget.addAll(paragraphs);
            return;
        }

        int mid = (paragraphs.size() + columns - 1) / columns;
        Tbl table = factory.createTbl();
        table.setTblPr(borderlessTablePr());
        Tr row = factory.createTr();
        row.setTrPr(factory.createTrPr());

        for (int col = 0; col < columns; col++) {
            Tc cell = factory.createTc();
            TcPr tcPr = factory.createTcPr();
            TblWidth width = factory.createTblWidth();
            width.setType("pct");
            width.setW(BigInteger.valueOf(5000L / columns));
            tcPr.setTcW(width);
            cell.setTcPr(tcPr);

            int from = col * mid;
            int to = Math.min(paragraphs.size(), from + mid);
            if (from >= to) {
                cell.getContent().add(factory.createP());
            } else {
                for (int i = from; i < to; i++) {
                    cell.getContent().add(paragraphs.get(i));
                }
            }
            row.getContent().add(cell);
        }
        table.getContent().add(row);
        contentTarget.add(table);
        contentTarget.add(factory.createP());
    }

    private Tc tableCell(String text, boolean bold, boolean alignRight) {
        Tc cell = factory.createTc();
        P paragraph = factory.createP();
        if (alignRight) {
            PPr pPr = factory.createPPr();
            Jc jc = factory.createJc();
            jc.setVal(JcEnumeration.RIGHT);
            pPr.setJc(jc);
            paragraph.setPPr(pPr);
        }
        paragraph.getContent().add(textRun(text == null ? "" : text, bold, false, null));
        cell.getContent().add(paragraph);
        return cell;
    }

    private TblPr borderlessTablePr() {
        TblPr tblPr = factory.createTblPr();
        TblWidth tblW = factory.createTblWidth();
        tblW.setType("pct");
        tblW.setW(BigInteger.valueOf(5000));
        tblPr.setTblW(tblW);
        return tblPr;
    }

    private void addBookmark(P paragraph, UUID uuid) {
        String name = bookmarkName(uuid);
        long id = bookmarkIdSequence++;

        CTBookmark start = factory.createCTBookmark();
        start.setId(BigInteger.valueOf(id));
        start.setName(name);
        paragraph.getContent().add(factory.createBodyBookmarkStart(start));

        // zero-width content so the bookmark has a range
        paragraph.getContent().add(textRun("\u200B", false, false, null));

        CTMarkupRange end = factory.createCTMarkupRange();
        end.setId(BigInteger.valueOf(id));
        paragraph.getContent().add(factory.createBodyBookmarkEnd(end));
    }

    private void addPageRefField(P paragraph, UUID uuid) {
        String name = bookmarkName(uuid);

        paragraph.getContent().add(fldCharRun(STFldCharType.BEGIN));
        paragraph.getContent().add(instrTextRun(" PAGEREF " + name + " \\h "));
        paragraph.getContent().add(fldCharRun(STFldCharType.SEPARATE));
        paragraph.getContent().add(textRun("1", false, false, null));
        paragraph.getContent().add(fldCharRun(STFldCharType.END));
    }

    private R fldCharRun(STFldCharType type) {
        R run = factory.createR();
        FldChar fldChar = factory.createFldChar();
        fldChar.setFldCharType(type);
        run.getContent().add(fldChar);
        return run;
    }

    private R instrTextRun(String instruction) {
        R run = factory.createR();
        Text text = factory.createText();
        text.setSpace("preserve");
        text.setValue(instruction);
        run.getContent().add(factory.createRInstrText(text));
        return run;
    }

    private R tabRun() {
        R run = factory.createR();
        run.getContent().add(factory.createRTab());
        return run;
    }

    private R textRun(String value, boolean bold, boolean italic, Integer fontSizeHalfPoints) {
        R run = factory.createR();
        RPr rPr = factory.createRPr();
        RFonts fonts = factory.createRFonts();
        fonts.setAscii(PrintPubLayoutMetrics.FONT_FAMILY);
        fonts.setHAnsi(PrintPubLayoutMetrics.FONT_FAMILY);
        fonts.setCs(PrintPubLayoutMetrics.FONT_FAMILY);
        fonts.setEastAsia(PrintPubLayoutMetrics.FONT_FAMILY);
        rPr.setRFonts(fonts);
        int sizeVal = fontSizeHalfPoints != null
                ? fontSizeHalfPoints
                : PrintPubLayoutMetrics.BODY_FONT_HALF_POINTS;
        HpsMeasure size = factory.createHpsMeasure();
        size.setVal(BigInteger.valueOf(sizeVal));
        rPr.setSz(size);
        rPr.setSzCs(size);
        if (bold) {
            rPr.setB(on());
        }
        if (italic) {
            rPr.setI(on());
        }
        run.setRPr(rPr);
        Text text = factory.createText();
        text.setSpace("preserve");
        text.setValue(value);
        run.getContent().add(text);
        return run;
    }

    private BooleanDefaultTrue on() {
        BooleanDefaultTrue value = factory.createBooleanDefaultTrue();
        value.setVal(Boolean.TRUE);
        return value;
    }

    private PPr pStyle(String styleId) {
        PPr pPr = factory.createPPr();
        PStyle style = factory.createPPrBasePStyle();
        style.setVal(styleId);
        pPr.setPStyle(style);
        return pPr;
    }

    private PPr pPrForRole(PrintPubTextRole role) {
        switch (role) {
        case TAXON_NAME_HIGHER:
            return withContentSpacing(null, PrintPubLayoutMetrics.TAXON_BEFORE_HIGHER_TWIPS);
        case TAXON_NAME_INTERMEDIATE:
            return withContentSpacing(null, PrintPubLayoutMetrics.TAXON_BEFORE_INTERMEDIATE_TWIPS);
        case TAXON_NAME_LOWER:
            return withContentSpacing(null, PrintPubLayoutMetrics.TAXON_BEFORE_LOWER_TWIPS);
        case FACT_GROUP_INDENT:
            return withHangingIndent(SMALL_HANGING_TWIPS);
        case TYPE_DESIGNATION_INDENT:
            // First line at synonym wrap depth; continuation further indented.
            return withContinuationHanging(PrintPubLayoutMetrics.MARKER_HANGING_TWIPS,
                    PrintPubLayoutMetrics.TYPE_CONTINUATION_TWIPS);
        case BIBLIOGRAPHY:
            return withHangingIndent(HANGING_INDENT_TWIPS);
        case SCIENTIFIC_NAME_INDEX:
            return withIndexTab();
        case TYPE_DESIGNATION:
        case SYNONYM:
            return withHangingIndent(PrintPubLayoutMetrics.MARKER_HANGING_TWIPS);
        case FACT_GROUP:
        case BODY:
        default:
            return withContentSpacing(null, 0L);
        }
    }

    /**
     * First line at {@code firstLineLeftTwips}; wrapped lines at
     * {@code firstLineLeftTwips + wrapExtraTwips}.
     */
    private PPr withContinuationHanging(long firstLineLeftTwips, long wrapExtraTwips) {
        PPr pPr = withContentSpacing(null, 0L);
        Ind ind = factory.createPPrBaseInd();
        ind.setLeft(BigInteger.valueOf(firstLineLeftTwips + wrapExtraTwips));
        ind.setHanging(BigInteger.valueOf(wrapExtraTwips));
        pPr.setInd(ind);
        return pPr;
    }

    /** Flat left indent with no hanging first line. */
    private PPr withLeftIndent(long leftTwips) {
        PPr pPr = withContentSpacing(null, 0L);
        Ind ind = factory.createPPrBaseInd();
        ind.setLeft(BigInteger.valueOf(leftTwips));
        pPr.setInd(ind);
        return pPr;
    }

    private PPr withIndexTab() {
        PPr pPr = withContentSpacing(null, 0L);
        Tabs tabs = factory.createTabs();
        CTTabStop tab = factory.createCTTabStop();
        tab.setVal(STTabJc.RIGHT);
        tab.setLeader(STTabTlc.DOT);
        tab.setPos(BigInteger.valueOf(INDEX_TAB_POS_TWIPS));
        tabs.getTab().add(tab);
        pPr.setTabs(tabs);
        pPr.getSpacing().setAfter(BigInteger.valueOf(PrintPubLayoutMetrics.INDEX_AFTER_TWIPS));
        return pPr;
    }

    private PPr withHangingIndent(long hangingTwips) {
        PPr pPr = withContentSpacing(null, 0L);
        Ind ind = factory.createPPrBaseInd();
        ind.setLeft(BigInteger.valueOf(hangingTwips));
        ind.setHanging(BigInteger.valueOf(hangingTwips));
        pPr.setInd(ind);
        return pPr;
    }

    private PPr withLeftIndent(PPr existing, long leftTwips) {
        PPr pPr = existing == null ? factory.createPPr() : existing;
        Ind ind = factory.createPPrBaseInd();
        ind.setLeft(BigInteger.valueOf(leftTwips));
        pPr.setInd(ind);
        return pPr;
    }

    /**
     * Explicit single line spacing and compact after-spacing so Word does not
     * apply its default ~1.15/1.5 line spacing and large paragraph gaps.
     * Taxon names pass a larger {@code beforeTwips} than content paragraphs.
     */
    private PPr withContentSpacing(PPr existing, long beforeTwips) {
        PPr pPr = existing == null ? factory.createPPr() : existing;
        Spacing spacing = factory.createPPrBaseSpacing();
        spacing.setBefore(BigInteger.valueOf(beforeTwips));
        spacing.setAfter(BigInteger.valueOf(PrintPubLayoutMetrics.CONTENT_AFTER_TWIPS));
        spacing.setLine(BigInteger.valueOf(PrintPubLayoutMetrics.DOCX_SINGLE_LINE));
        spacing.setLineRule(STLineSpacingRule.AUTO);
        pPr.setSpacing(spacing);
        return pPr;
    }

    private static String bookmarkName(UUID uuid) {
        return "bm_" + uuid.toString().replace("-", "");
    }

    @Override
    public byte[] getResultBytes() {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            wordPackage.save(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize DOCX document", e);
        }
    }

    @Override
    public String getTimestampedFileName() {
        return "printpub_" + System.currentTimeMillis() + ".docx";
    }
}
