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
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Chunk;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.Rectangle;
import com.itextpdf.text.TabSettings;
import com.itextpdf.text.TabStop;
import com.itextpdf.text.pdf.BaseFont;
import com.itextpdf.text.pdf.ColumnText;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfPageEventHelper;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.pdf.draw.DottedLineSeparator;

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
 * Document interpreter rendering Print/Publication output as PDF via iText 5.
 *
 * <p>
 * Embeds Liberation Serif (Times-metric-compatible, OFL) with Unicode coverage
 * for symbols such as {@code ≡} and {@code −}. ODT/DOCX use
 * {@link PrintPubLayoutMetrics#FONT_FAMILY} (Times New Roman) by name.
 * </p>
 *
 * Page backlinks for the scientific name index use destinations recorded when
 * {@link RunType#REFERENCE_MARK} is written; {@link RunType#PAGE_REFERENCE}
 * then emits the known page number (index is rendered after the body).
 */
public class PrintPubPdfInterpreter implements IPrintPubDocumentInterpreter {

    private static final float INDENT_CM = PrintPubLayoutMetrics.BLOCK_INDENT_PT;
    private static final float COLUMN_GAP = 12f;
    private static final String FONT_DIR = "/eu/etaxonomy/cdm/io/print/fonts/";
    private static final String FONT_REGULAR = FONT_DIR + "LiberationSerif-Regular.ttf";
    private static final String FONT_BOLD = FONT_DIR + "LiberationSerif-Bold.ttf";
    private static final String FONT_ITALIC = FONT_DIR + "LiberationSerif-Italic.ttf";
    private static final String FONT_BOLD_ITALIC = FONT_DIR + "LiberationSerif-BoldItalic.ttf";

    private final Document document;
    private final ByteArrayOutputStream output;
    private final PdfWriter writer;

    private final BaseFont baseRegular;
    private final BaseFont baseBold;
    private final BaseFont baseItalic;
    private final BaseFont baseBoldItalic;
    private final Font fontBody;
    private final Font fontBold;
    private final Font fontItalic;
    private final Font fontBoldItalic;
    private final Font[] headingFonts;

    private final Map<UUID, Integer> destinationPages = new HashMap<>();

    public PrintPubPdfInterpreter() throws DocumentException {
        this.output = new ByteArrayOutputStream();
        // Extra bottom margin leaves room for the centered page number footer.
        this.document = new Document(PageSize.A4, 36f, 36f, 36f, 48f);
        this.writer = PdfWriter.getInstance(document, output);
        this.baseRegular = loadEmbeddedFont(FONT_REGULAR, "LiberationSerif-Regular.ttf");
        this.baseBold = loadEmbeddedFont(FONT_BOLD, "LiberationSerif-Bold.ttf");
        this.baseItalic = loadEmbeddedFont(FONT_ITALIC, "LiberationSerif-Italic.ttf");
        this.baseBoldItalic = loadEmbeddedFont(FONT_BOLD_ITALIC, "LiberationSerif-BoldItalic.ttf");
        this.writer.setPageEvent(new PageNumberFooter(faceFont(baseRegular, 9f)));
        this.document.open();

        this.fontBody = faceFont(baseRegular, PrintPubLayoutMetrics.BODY_FONT_PT);
        this.fontBold = faceFont(baseBold, PrintPubLayoutMetrics.BODY_FONT_PT);
        this.fontItalic = faceFont(baseItalic, PrintPubLayoutMetrics.BODY_FONT_PT);
        this.fontBoldItalic = faceFont(baseBoldItalic, PrintPubLayoutMetrics.BODY_FONT_PT);

        // Section headers (H1–H6); taxon-name sizes come from PrintPubLayoutMetrics.
        this.headingFonts = new Font[PrintPubLayoutMetrics.SECTION_HEADING_FONT_PT.length];
        for (int i = 0; i < headingFonts.length; i++) {
            headingFonts[i] = faceFont(baseBold, PrintPubLayoutMetrics.SECTION_HEADING_FONT_PT[i]);
        }
    }

    private static Font faceFont(BaseFont baseFont, float size) {
        return new Font(baseFont, size, Font.NORMAL, BaseColor.BLACK);
    }

    private static BaseFont loadEmbeddedFont(String resourcePath, String logicalName) throws DocumentException {
        try (InputStream in = PrintPubPdfInterpreter.class.getResourceAsStream(resourcePath)) {
            if (in == null) {
                throw new DocumentException("Missing PDF font resource: " + resourcePath);
            }
            byte[] fontBytes = in.readAllBytes();
            return BaseFont.createFont(
                    logicalName,
                    BaseFont.IDENTITY_H,
                    BaseFont.EMBEDDED,
                    true,
                    fontBytes,
                    null);
        } catch (DocumentException e) {
            throw e;
        } catch (Exception e) {
            throw new DocumentException("Failed to load PDF font " + logicalName + ": " + e.getMessage());
        }
    }

    /**
     * Draws the current page number centered in the bottom margin of every page.
     */
    private static final class PageNumberFooter extends PdfPageEventHelper {

        private final Font pageNumberFont;

        private PageNumberFooter(Font pageNumberFont) {
            this.pageNumberFont = pageNumberFont;
        }

        @Override
        public void onEndPage(PdfWriter writer, Document document) {
            Phrase pageNumber = new Phrase(String.valueOf(writer.getPageNumber()), pageNumberFont);
            ColumnText.showTextAligned(
                    writer.getDirectContent(),
                    Element.ALIGN_CENTER,
                    pageNumber,
                    (document.right() + document.left()) / 2f,
                    document.bottom() - 20f,
                    0);
        }
    }

    @Override
    public void visit(IPrintPubDocumentElement element) {
        try {
            if (element instanceof PrintPubSectionHeaderElement) {
                renderSectionHeader((PrintPubSectionHeaderElement) element);
            } else if (element instanceof PrintPubParagraphElement) {
                renderParagraph((PrintPubParagraphElement) element);
            } else if (element instanceof PrintPubLabeledTextElement) {
                renderLabeledText((PrintPubLabeledTextElement) element);
            } else if (element instanceof PrintPubPageBreakElement) {
                document.newPage();
            } else if (element instanceof PrintPubTextRunElement) {
                renderTextRun((PrintPubTextRunElement) element);
            } else if (element instanceof PrintPubTableElement) {
                renderTable((PrintPubTableElement) element);
            } else if (element instanceof PrintPubColumnSectionElement) {
                renderColumnSection((PrintPubColumnSectionElement) element);
            }
        } catch (DocumentException e) {
            throw new RuntimeException("Failed to render PDF element: " + e.getMessage(), e);
        }
    }

    private void renderColumnSection(PrintPubColumnSectionElement section) throws DocumentException {

        List<Paragraph> paragraphs = new ArrayList<>();
        float columnWidth = columnContentWidth(section.getColumnCount());
        for (IPrintPubDocumentElement child : section.getChildren()) {
            if (child instanceof PrintPubTextRunElement textRun) {
                paragraphs.add(buildTextRunParagraph(textRun, columnWidth));
            }
        }
        if (paragraphs.isEmpty()) {
            return;
        }

        int columns = Math.max(1, section.getColumnCount());
        if (columns == 1) {
            for (Paragraph paragraph : paragraphs) {
                document.add(paragraph);
            }
            return;
        }

        // Balanced columns: first half left, second half right (classic index layout).
        int mid = (paragraphs.size() + columns - 1) / columns;
        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100f);
        table.setSpacingBefore(4f);
        table.setSpacingAfter(6f);
        table.setSplitLate(false);

        for (int col = 0; col < columns; col++) {
            PdfPCell cell = new PdfPCell();
            cell.setBorder(Rectangle.NO_BORDER);
            cell.setPadding(0f);
            if (col == 0) {
                cell.setPaddingRight(COLUMN_GAP / 2f);
            } else if (col == columns - 1) {
                cell.setPaddingLeft(COLUMN_GAP / 2f);
            } else {
                cell.setPaddingLeft(COLUMN_GAP / 4f);
                cell.setPaddingRight(COLUMN_GAP / 4f);
            }
            int from = col * mid;
            int to = Math.min(paragraphs.size(), from + mid);
            for (int i = from; i < to; i++) {
                cell.addElement(paragraphs.get(i));
            }
            if (from >= to) {
                cell.addElement(new Paragraph(" "));
            }
            table.addCell(cell);
        }
        document.add(table);
    }

    private float columnContentWidth(int columnCount) {
        float usable = document.right() - document.left();
        int columns = Math.max(1, columnCount);
        return (usable - COLUMN_GAP * (columns - 1)) / columns;
    }

    private void renderTable(PrintPubTableElement tableElement) throws DocumentException {

        List<String> columnHeaders = tableElement.getColumnHeaders();
        List<String> rowLabels = tableElement.getRowLabels();
        List<List<String>> data = tableElement.getData();
        int columns = columnHeaders.size() + 1;

        PdfPTable table = new PdfPTable(columns);
        table.setWidthPercentage(100f);
        table.setSpacingBefore(6f);
        table.setSpacingAfter(8f);

        table.addCell(headerCell(tableElement.getCornerHeader()));
        for (String header : columnHeaders) {
            table.addCell(headerCell(header));
        }

        for (int i = 0; i < rowLabels.size(); i++) {
            boolean totalRow = i == rowLabels.size() - 1;
            Font labelFont = totalRow ? fontBold : fontBody;
            table.addCell(bodyCell(rowLabels.get(i), labelFont, Element.ALIGN_LEFT));

            List<String> row = i < data.size() ? data.get(i) : List.of();
            for (int j = 0; j < columnHeaders.size(); j++) {
                String value = j < row.size() && row.get(j) != null ? row.get(j) : "";
                table.addCell(bodyCell(value, totalRow ? fontBold : fontBody, Element.ALIGN_RIGHT));
            }
        }

        document.add(table);
    }

    private PdfPCell headerCell(String text) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, fontBold));
        cell.setPadding(4f);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        return cell;
    }

    private PdfPCell bodyCell(String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text == null ? "" : text, font));
        cell.setPadding(4f);
        cell.setHorizontalAlignment(alignment);
        return cell;
    }

    private void renderSectionHeader(PrintPubSectionHeaderElement header) throws DocumentException {
        int level = Math.max(1, Math.min(6, header.getLevel()));
        Paragraph p = new Paragraph(header.getTitle() == null ? "" : header.getTitle(), headingFonts[level - 1]);
        p.setSpacingBefore(10f);
        p.setSpacingAfter(6f);
        document.add(p);
    }

    private void renderParagraph(PrintPubParagraphElement para) throws DocumentException {
        Paragraph p = new Paragraph(para.getText() == null ? "" : para.getText(), fontBody);
        if (para.isIndented()) {
            p.setIndentationLeft(INDENT_CM);
        }
        p.setSpacingAfter(PrintPubLayoutMetrics.CONTENT_AFTER_PT);
        document.add(p);
    }

    private void renderLabeledText(PrintPubLabeledTextElement labeled) throws DocumentException {
        Paragraph p = new Paragraph();
        p.setSpacingAfter(PrintPubLayoutMetrics.CONTENT_AFTER_PT);
        p.add(new Chunk((labeled.getLabel() == null ? "" : labeled.getLabel()) + ": ", fontBold));
        p.add(new Chunk(labeled.getText() == null ? "" : labeled.getText(), fontBody));
        document.add(p);
    }

    private void renderTextRun(PrintPubTextRunElement element) throws DocumentException {
        document.add(buildTextRunParagraph(element, document.right() - document.left()));
    }

    private Paragraph buildTextRunParagraph(PrintPubTextRunElement element, float contentWidth)
            throws DocumentException {

        Paragraph paragraph = new Paragraph();
        paragraph.setSpacingAfter(element.getRole() == PrintPubTextRole.SCIENTIFIC_NAME_INDEX
                ? PrintPubLayoutMetrics.INDEX_AFTER_PT
                : PrintPubLayoutMetrics.CONTENT_AFTER_PT);
        applyRoleLayout(paragraph, element.getRole(), contentWidth);

        if (element.getLabel() != null) {
            paragraph.add(new Chunk(element.getLabel() + ": ", fontBold));
        }

        for (Run run : element.getRuns()) {
            if (run.type == RunType.LINE_BREAK) {
                paragraph.add(Chunk.NEWLINE);
                continue;
            }
            if (run.type == RunType.DOT_LEADER) {
                // name␠␠[dotted tab]␠␠pages — at least two spaces on each side of the dots
                paragraph.add(new Chunk("  ", fontBody));
                paragraph.add(Chunk.TABBING);
                paragraph.add(new Chunk("  ", fontBody));
                continue;
            }
            if (run.type == RunType.REFERENCE_MARK) {
                if (run.uuid != null) {
                    destinationPages.put(run.uuid, writer.getPageNumber());
                    Chunk dest = new Chunk("\u200B"); // zero-width space as destination anchor
                    dest.setLocalDestination(run.uuid.toString());
                    paragraph.add(dest);
                }
                continue;
            }
            if (run.type == RunType.PAGE_REFERENCE) {
                String pageText = "?";
                if (run.uuid != null) {
                    Integer page = destinationPages.get(run.uuid);
                    if (page != null) {
                        pageText = String.valueOf(page);
                    }
                }
                Chunk pageChunk = new Chunk(pageText, fontBody);
                if (run.uuid != null) {
                    pageChunk.setLocalGoto(run.uuid.toString());
                }
                paragraph.add(pageChunk);
                continue;
            }

            Font font = fontFor(element.getRole(), run.type);
            paragraph.add(new Chunk(run.text == null ? "" : run.text, font));
        }

        return paragraph;
    }

    private Font fontFor(PrintPubTextRole role, RunType runType) {
        float size = taxonFontSizePt(role);
        BaseFont face = baseRegular;
        if (runType == RunType.BOLD) {
            face = baseBold;
        } else if (runType == RunType.ITALIC || runType == RunType.CDM_REFERENCE) {
            face = baseItalic;
        } else if (runType == RunType.BOLD_ITALIC) {
            face = baseBoldItalic;
        }
        if (size == PrintPubLayoutMetrics.BODY_FONT_PT) {
            if (face == baseBold) {
                return fontBold;
            }
            if (face == baseItalic) {
                return fontItalic;
            }
            if (face == baseBoldItalic) {
                return fontBoldItalic;
            }
            return fontBody;
        }
        return faceFont(face, size);
    }

    private static float taxonFontSizePt(PrintPubTextRole role) {
        if (role == null) {
            return PrintPubLayoutMetrics.BODY_FONT_PT;
        }
        return switch (role) {
        case TAXON_NAME_HIGHER -> PrintPubLayoutMetrics.TAXON_FONT_HIGHER_PT;
        case TAXON_NAME_INTERMEDIATE -> PrintPubLayoutMetrics.TAXON_FONT_INTERMEDIATE_PT;
        case TAXON_NAME_LOWER -> PrintPubLayoutMetrics.TAXON_FONT_LOWER_PT;
        default -> PrintPubLayoutMetrics.BODY_FONT_PT;
        };
    }

    private void applyRoleLayout(Paragraph paragraph, PrintPubTextRole role, float contentWidth) {
        switch (role) {
        case TAXON_NAME_HIGHER:
            paragraph.setSpacingBefore(PrintPubLayoutMetrics.TAXON_BEFORE_HIGHER_PT);
            break;
        case TAXON_NAME_INTERMEDIATE:
            paragraph.setSpacingBefore(PrintPubLayoutMetrics.TAXON_BEFORE_INTERMEDIATE_PT);
            break;
        case TAXON_NAME_LOWER:
            paragraph.setSpacingBefore(PrintPubLayoutMetrics.TAXON_BEFORE_LOWER_PT);
            break;
        case FACT_GROUP_INDENT:
            paragraph.setIndentationLeft(INDENT_CM * 0.6f);
            paragraph.setFirstLineIndent(-INDENT_CM * 0.6f);
            break;
        case TYPE_DESIGNATION_INDENT:
            // First line at synonym wrap depth; continuation further indented.
            paragraph.setIndentationLeft(PrintPubLayoutMetrics.TYPE_INDENT_LEFT_PT);
            paragraph.setFirstLineIndent(-PrintPubLayoutMetrics.TYPE_CONTINUATION_PT);
            break;
        case BIBLIOGRAPHY:
            paragraph.setIndentationLeft(INDENT_CM);
            paragraph.setFirstLineIndent(-INDENT_CM);
            break;
        case SCIENTIFIC_NAME_INDEX:
            DottedLineSeparator leader = new DottedLineSeparator();
            leader.setGap(1.5f);
            TabStop tabStop = new TabStop(Math.max(40f, contentWidth), leader, TabStop.Alignment.RIGHT);
            paragraph.setTabSettings(new TabSettings(List.of(tabStop)));
            break;
        case TYPE_DESIGNATION:
        case SYNONYM:
            paragraph.setIndentationLeft(PrintPubLayoutMetrics.MARKER_HANGING_PT);
            paragraph.setFirstLineIndent(-PrintPubLayoutMetrics.MARKER_HANGING_PT);
            break;
        case FACT_GROUP:
        case BODY:
        default:
            break;
        }
    }

    @Override
    public byte[] getResultBytes() {
        try {
            if (document.isOpen()) {
                document.close();
            }
            return output.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize PDF document", e);
        }
    }

    @Override
    public String getTimestampedFileName() {
        return "printpub_" + System.currentTimeMillis() + ".pdf";
    }
}
