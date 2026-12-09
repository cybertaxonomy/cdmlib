/**
 * Copyright (C) 2025 EDIT
 * European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version 1.1
 * See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.io.print.render;

import java.io.ByteArrayOutputStream;
import java.util.List;

import org.odftoolkit.odfdom.doc.OdfTextDocument;
import org.odftoolkit.odfdom.doc.table.OdfTable;
import org.odftoolkit.odfdom.doc.table.OdfTableCell;
import org.odftoolkit.odfdom.doc.table.OdfTableRow;
import org.odftoolkit.odfdom.dom.OdfContentDom;
import org.odftoolkit.odfdom.dom.OdfDocumentNamespace;
import org.odftoolkit.odfdom.dom.OdfStylesDom;
import org.odftoolkit.odfdom.dom.element.style.StyleColumnElement;
import org.odftoolkit.odfdom.dom.element.style.StyleColumnsElement;
import org.odftoolkit.odfdom.dom.element.style.StyleFooterElement;
import org.odftoolkit.odfdom.dom.element.style.StyleMasterPageElement;
import org.odftoolkit.odfdom.dom.element.style.StyleParagraphPropertiesElement;
import org.odftoolkit.odfdom.dom.element.style.StyleSectionPropertiesElement;
import org.odftoolkit.odfdom.dom.element.style.StyleTabStopElement;
import org.odftoolkit.odfdom.dom.element.style.StyleTabStopsElement;
import org.odftoolkit.odfdom.dom.element.text.TextHElement;
import org.odftoolkit.odfdom.dom.element.text.TextLineBreakElement;
import org.odftoolkit.odfdom.dom.element.text.TextPElement;
import org.odftoolkit.odfdom.dom.element.text.TextPageNumberElement;
import org.odftoolkit.odfdom.dom.element.text.TextReferenceMarkElement;
import org.odftoolkit.odfdom.dom.element.text.TextReferenceRefElement;
import org.odftoolkit.odfdom.dom.element.text.TextSElement;
import org.odftoolkit.odfdom.dom.element.text.TextSectionElement;
import org.odftoolkit.odfdom.dom.element.text.TextSpanElement;
import org.odftoolkit.odfdom.dom.element.text.TextTabElement;
import org.odftoolkit.odfdom.dom.style.OdfStyleFamily;
import org.odftoolkit.odfdom.dom.style.props.OdfParagraphProperties;
import org.odftoolkit.odfdom.dom.style.props.OdfTextProperties;
import org.odftoolkit.odfdom.incubator.doc.style.OdfStyle;
import org.odftoolkit.odfdom.pkg.OdfElement;
import org.w3c.dom.NodeList;

import eu.etaxonomy.cdm.io.print.docmodel.IPrintPubDocumentElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubColumnSectionElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubLabeledTextElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubParagraphElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTableElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.util.PrintPubLayoutMetrics;

/**
 * Document interpreter rendering Print/Publication output as ODT.
 *
 * Uses ODFDOM APIs to generate a styled OpenDocument Text file suitable for
 * word processor-based publication.
 */
public class PrintPubOdtInterpreter implements IPrintPubDocumentInterpreter {

    private static final String INDEX_ENTRY_STYLE = "PrintPubScientificNameIndex";
    private static final String TWO_COLUMN_SECTION_STYLE = "PrintPubTwoColumns";
    /** Right tab within a ~half-page column for page numbers with dotted leaders. */
    private static final String INDEX_TAB_POSITION = "8.0cm";

    private final OdfTextDocument document;
    private final OdfContentDom contentDom;
    private OdfElement textRoot;
    private int sectionCounter = 0;

    public PrintPubOdtInterpreter() throws Exception {
        this.document = OdfTextDocument.newTextDocument();
        this.contentDom = document.getContentDom();
        this.textRoot = (OdfElement) contentDom.getElementsByTagName("office:text").item(0);

        ensureStyles();
        ensurePageNumberFooter();
    }

    /**
     * Adds a centered {@code text:page-number} field to the default master-page footer.
     */
    private void ensurePageNumberFooter() throws Exception {
        OdfStylesDom stylesDom = document.getStylesDom();
        NodeList masterPages = stylesDom.getElementsByTagNameNS(
                OdfDocumentNamespace.STYLE.getUri(), "master-page");
        if (masterPages.getLength() == 0) {
            return;
        }

        StyleMasterPageElement masterPage = (StyleMasterPageElement) masterPages.item(0);
        NodeList existingFooters = masterPage.getElementsByTagNameNS(
                OdfDocumentNamespace.STYLE.getUri(), "footer");
        StyleFooterElement footer;
        if (existingFooters.getLength() > 0) {
            footer = (StyleFooterElement) existingFooters.item(0);
            while (footer.hasChildNodes()) {
                footer.removeChild(footer.getFirstChild());
            }
        } else {
            footer = masterPage.newStyleFooterElement();
        }

        TextPElement paragraph = footer.newTextPElement();
        paragraph.setProperty(OdfParagraphProperties.TextAlign, "center");
        TextPageNumberElement pageNumber = stylesDom.newOdfElement(TextPageNumberElement.class);
        pageNumber.setStyleNumFormatAttribute("1");
        pageNumber.setTextContent("1");
        paragraph.appendChild(pageNumber);
    }

    private void ensureStyles() {

        // ---------- TEXT STYLES ----------
        // Character styles must not set FontSize — that would override larger
        // taxon paragraph sizes for bold/italic name runs.
        OdfStyle bold = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Text);
        bold.setStyleNameAttribute("PrintPubBold");
        applyDocumentFontFamily(bold);
        bold.setProperty(OdfTextProperties.FontWeight, "bold");

        OdfStyle italic = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Text);
        italic.setStyleNameAttribute("PrintPubItalic");
        applyDocumentFontFamily(italic);
        italic.setProperty(OdfTextProperties.FontStyle, "italic");

        OdfStyle boldItalic = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Text);

        boldItalic.setStyleNameAttribute("PrintPubBoldItalic");
        applyDocumentFontFamily(boldItalic);
        boldItalic.setProperty(OdfTextProperties.FontWeight, "bold");
        boldItalic.setProperty(OdfTextProperties.FontStyle, "italic");

        // ---------- PARAGRAPH STYLES ----------
        OdfStyle body = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);
        body.setStyleNameAttribute("PrintPubBody");
        body.setProperty(OdfParagraphProperties.MarginLeft, "0cm");
        applyDocumentTypeface(body, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        applyCompactVerticalSpacing(body);

        OdfStyle indent = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);
        indent.setStyleNameAttribute("PrintPubIndent");
        indent.setProperty(OdfParagraphProperties.MarginLeft, "0.8cm");
        applyDocumentTypeface(indent, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        applyCompactVerticalSpacing(indent);

        OdfStyle pageBreak = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);
        pageBreak.setStyleNameAttribute("PrintPubPageBreak");
        pageBreak.setProperty(OdfParagraphProperties.BreakBefore, "page");

        // ---------- HEADINGS ----------
        for (int level = 1; level <= 6; level++) {

            OdfStyle heading = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);
            heading.setStyleNameAttribute("PrintPubHeading" + level);
            applyDocumentTypeface(heading,
                    PrintPubLayoutMetrics.pointsToPt(PrintPubLayoutMetrics.sectionHeadingFontPt(level)));
            heading.setProperty(OdfTextProperties.FontWeight, "bold");
            heading.setProperty(OdfParagraphProperties.MarginTop, PrintPubLayoutMetrics.TAXON_BEFORE_HIGHER_CM);
            heading.setProperty(OdfParagraphProperties.MarginBottom, PrintPubLayoutMetrics.CONTENT_AFTER_CM);
            heading.setProperty(OdfParagraphProperties.LineHeight, "100%");
        }

        // ---------- TAXON NAME STYLE ----------
        // Larger top margin than content paragraphs so taxa stand out clearly.

        createTaxonNameStyle("PrintPubTaxonNameHigher", PrintPubLayoutMetrics.TAXON_FONT_HIGHER_PT_STR,
                PrintPubLayoutMetrics.TAXON_BEFORE_HIGHER_CM, PrintPubLayoutMetrics.CONTENT_AFTER_CM);
        createTaxonNameStyle("PrintPubTaxonNameIntermediate", PrintPubLayoutMetrics.TAXON_FONT_INTERMEDIATE_PT_STR,
                PrintPubLayoutMetrics.TAXON_BEFORE_INTERMEDIATE_CM, PrintPubLayoutMetrics.CONTENT_AFTER_CM);
        createTaxonNameStyle("PrintPubTaxonNameLower", PrintPubLayoutMetrics.TAXON_FONT_LOWER_PT_STR,
                PrintPubLayoutMetrics.TAXON_BEFORE_LOWER_CM, PrintPubLayoutMetrics.CONTENT_AFTER_CM);

        // ---------- BIBLIOGRAPHY ----------

        OdfStyle bibliography = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);

        bibliography.setStyleNameAttribute("PrintPubBibliography");
        bibliography.setProperty(OdfParagraphProperties.MarginLeft, "1cm");
        bibliography.setProperty(OdfParagraphProperties.TextIndent, "-1cm");
        applyDocumentTypeface(bibliography, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        applyCompactVerticalSpacing(bibliography);

        // ---------- FACT GROUP ----------

        OdfStyle factGroup = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);

        factGroup.setStyleNameAttribute("PrintPubFactGroup");
        factGroup.setProperty(OdfParagraphProperties.MarginLeft, "0.5cm");
        factGroup.setProperty(OdfParagraphProperties.TextIndent, "-0.5cm");
        applyDocumentTypeface(factGroup, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        applyCompactVerticalSpacing(factGroup);

        // ---------- TYPE DESIGNATIONS ----------
        // Unindented: same first-line depth as synonyms.
        // Indented: first line at synonym wrap depth; wraps further by TYPE_CONTINUATION.

        OdfStyle typeDesignation = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);

        typeDesignation.setStyleNameAttribute("PrintPubTypeDesignation");
        typeDesignation.setProperty(OdfParagraphProperties.MarginLeft, PrintPubLayoutMetrics.MARKER_HANGING_CM);
        typeDesignation.setProperty(OdfParagraphProperties.TextIndent, "-" + PrintPubLayoutMetrics.MARKER_HANGING_CM);
        applyDocumentTypeface(typeDesignation, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        applyCompactVerticalSpacing(typeDesignation);

        OdfStyle typeDesignationIndent = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);

        typeDesignationIndent.setStyleNameAttribute("PrintPubTypeDesignationIndent");
        typeDesignationIndent.setProperty(OdfParagraphProperties.MarginLeft, PrintPubLayoutMetrics.TYPE_INDENT_LEFT_CM);
        typeDesignationIndent.setProperty(OdfParagraphProperties.TextIndent,
                "-" + PrintPubLayoutMetrics.TYPE_CONTINUATION_CM);
        applyDocumentTypeface(typeDesignationIndent, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        applyCompactVerticalSpacing(typeDesignationIndent);

        // ---------- SYNONYMS ----------
        // Hanging indent past "= "/"≡ "/"− " so wraps align under the name text.

        OdfStyle synonym = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);

        synonym.setStyleNameAttribute("PrintPubSynonym");
        synonym.setProperty(OdfParagraphProperties.MarginLeft, PrintPubLayoutMetrics.MARKER_HANGING_CM);
        synonym.setProperty(OdfParagraphProperties.TextIndent, "-" + PrintPubLayoutMetrics.MARKER_HANGING_CM);
        applyDocumentTypeface(synonym, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        applyCompactVerticalSpacing(synonym);

        // ---------- SCIENTIFIC NAME INDEX (dot leaders) ----------

        OdfStyle indexEntry = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);
        indexEntry.setStyleNameAttribute(INDEX_ENTRY_STYLE);
        applyDocumentTypeface(indexEntry, PrintPubLayoutMetrics.BODY_FONT_PT_STR);
        StyleParagraphPropertiesElement indexParaProps = indexEntry.newStyleParagraphPropertiesElement();
        indexParaProps.setFoMarginLeftAttribute("0cm");
        indexParaProps.setFoMarginTopAttribute("0cm");
        indexParaProps.setFoMarginBottomAttribute(PrintPubLayoutMetrics.INDEX_AFTER_CM);
        indexParaProps.setFoLineHeightAttribute("100%");
        StyleTabStopsElement tabStops = indexParaProps.newStyleTabStopsElement();
        StyleTabStopElement tabStop = tabStops.newStyleTabStopElement(INDEX_TAB_POSITION, "right");
        tabStop.setStyleLeaderStyleAttribute("dotted");
        tabStop.setStyleLeaderTextAttribute(".");

        // ---------- TWO-COLUMN SECTION ----------

        OdfStyle twoColumns = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Section);
        twoColumns.setStyleNameAttribute(TWO_COLUMN_SECTION_STYLE);
        StyleSectionPropertiesElement sectionProps = twoColumns.newStyleSectionPropertiesElement();
        StyleColumnsElement columns = sectionProps.newStyleColumnsElement(2);
        columns.setFoColumnGapAttribute("0.5cm");
        StyleColumnElement left = columns.newStyleColumnElement("1*");
        left.setFoStartIndentAttribute("0cm");
        left.setFoEndIndentAttribute("0cm");
        StyleColumnElement right = columns.newStyleColumnElement("1*");
        right.setFoStartIndentAttribute("0cm");
        right.setFoEndIndentAttribute("0cm");
    }

    private void createTaxonNameStyle(String styleName, String fontSize, String marginTop, String marginBottom) {

        OdfStyle style = contentDom.getOrCreateAutomaticStyles().newStyle(OdfStyleFamily.Paragraph);

        style.setStyleNameAttribute(styleName);
        applyDocumentTypeface(style, fontSize);
        style.setProperty(OdfParagraphProperties.MarginTop, marginTop);
        style.setProperty(OdfParagraphProperties.MarginBottom, marginBottom);
        style.setProperty(OdfParagraphProperties.LineHeight, "100%");
    }

    private void applyDocumentFontFamily(OdfStyle style) {
        style.setProperty(OdfTextProperties.FontFamily, PrintPubLayoutMetrics.FONT_FAMILY);
        style.setProperty(OdfTextProperties.FontName, PrintPubLayoutMetrics.FONT_FAMILY);
    }

    private void applyDocumentTypeface(OdfStyle style, String fontSize) {
        applyDocumentFontFamily(style);
        style.setProperty(OdfTextProperties.FontSize, fontSize);
    }

    /** Tight within-taxon spacing: no top gap, small bottom gap, single line height. */
    private void applyCompactVerticalSpacing(OdfStyle style) {
        style.setProperty(OdfParagraphProperties.MarginTop, "0cm");
        style.setProperty(OdfParagraphProperties.MarginBottom, PrintPubLayoutMetrics.CONTENT_AFTER_CM);
        style.setProperty(OdfParagraphProperties.LineHeight, "100%");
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

    private void renderColumnSection(PrintPubColumnSectionElement section) {

        TextSectionElement sectionElement = contentDom.newOdfElement(TextSectionElement.class);
        sectionElement.setTextNameAttribute("PrintPubColumns" + (++sectionCounter));
        if (section.getColumnCount() == 2) {
            sectionElement.setTextStyleNameAttribute(TWO_COLUMN_SECTION_STYLE);
        }
        textRoot.appendChild(sectionElement);

        OdfElement previousRoot = textRoot;
        textRoot = sectionElement;
        try {
            for (IPrintPubDocumentElement child : section.getChildren()) {
                child.accept(this);
            }
        } finally {
            textRoot = previousRoot;
        }
    }

    private void renderTable(PrintPubTableElement tableElement) {

        List<String> columnHeaders = tableElement.getColumnHeaders();
        List<String> rowLabels = tableElement.getRowLabels();
        List<List<String>> data = tableElement.getData();

        String[] columnLabelArray = columnHeaders.toArray(String[]::new);
        String[] rowLabelArray = rowLabels.toArray(String[]::new);
        String[][] dataArray = new String[rowLabels.size()][columnHeaders.size()];
        for (int i = 0; i < rowLabels.size(); i++) {
            List<String> row = i < data.size() ? data.get(i) : List.of();
            for (int j = 0; j < columnHeaders.size(); j++) {
                dataArray[i][j] = j < row.size() && row.get(j) != null ? row.get(j) : "";
            }
        }

        OdfTable table = OdfTable.newTable(textRoot, rowLabelArray, columnLabelArray, dataArray);
        if (table == null) {
            return;
        }

        OdfTableCell corner = table.getCellByPosition(0, 0);
        corner.setStringValue(tableElement.getCornerHeader());
        applyBoldCellText(corner);

        OdfTableRow headerRow = table.getRowByIndex(0);
        for (int j = 1; j <= columnHeaders.size(); j++) {
            applyBoldCellText(headerRow.getCellByIndex(j));
        }

        if (!rowLabels.isEmpty()) {
            OdfTableRow totalRow = table.getRowByIndex(rowLabels.size());
            for (int j = 0; j <= columnHeaders.size(); j++) {
                applyBoldCellText(totalRow.getCellByIndex(j));
            }
        }
    }

    private void applyBoldCellText(OdfTableCell cell) {
        if (cell == null) {
            return;
        }
        String value = cell.getStringValue();
        if (value == null) {
            value = "";
        }
        cell.setDisplayText(value, "PrintPubBold");
    }

    // =============================
    // Rendering helpers
    // =============================

    private void renderSectionHeader(PrintPubSectionHeaderElement header) {

        int level = Math.max(1, Math.min(6, header.getLevel()));

        TextHElement h = contentDom.newOdfElement(TextHElement.class);
        h.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubHeading" + level);
        h.setAttribute("text:outline-level", Integer.toString(level));
        h.setTextContent(header.getTitle());

        textRoot.appendChild(h);
    }

    private void renderParagraph(PrintPubParagraphElement para) {

        TextPElement p = contentDom.newOdfElement(TextPElement.class);
        p.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name",
                para.isIndented() ? "PrintPubIndent" : "PrintPubBody");
        p.setTextContent(para.getText());

        textRoot.appendChild(p);
    }

    private void renderLabeledText(PrintPubLabeledTextElement labeled) {

        TextPElement p = contentDom.newOdfElement(TextPElement.class);
        p.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubBody");

        TextSpanElement label = contentDom.newOdfElement(TextSpanElement.class);
        label.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubBold");
        label.setTextContent(labeled.getLabel() + ": ");

        TextSpanElement value = contentDom.newOdfElement(TextSpanElement.class);
        value.setTextContent(labeled.getText());

        p.appendChild(label);
        p.appendChild(value);

        textRoot.appendChild(p);
    }

    private void renderPageBreak() {

        TextPElement p = contentDom.newOdfElement(TextPElement.class);
        p.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubPageBreak");
        textRoot.appendChild(p);
    }

    private void renderTextRun(PrintPubTextRunElement element) {

        TextPElement paragraph = contentDom.newOdfElement(TextPElement.class);

        String styleName;

        switch (element.getRole()) {
        case TAXON_NAME_HIGHER:
            styleName = "PrintPubTaxonNameHigher";
            break;

        case TAXON_NAME_INTERMEDIATE:
            styleName = "PrintPubTaxonNameIntermediate";
            break;

        case TAXON_NAME_LOWER:
            styleName = "PrintPubTaxonNameLower";
            break;

        case FACT_GROUP_INDENT:
            styleName = "PrintPubFactGroup";
            break;

        case FACT_GROUP:
            styleName = "PrintPubBody";
            break;

        case TYPE_DESIGNATION:
            styleName = "PrintPubTypeDesignation";
            break;

        case TYPE_DESIGNATION_INDENT:
            styleName = "PrintPubTypeDesignationIndent";
            break;

        case SYNONYM:
            styleName = "PrintPubSynonym";
            break;

        case BIBLIOGRAPHY:
            styleName = "PrintPubBibliography";
            break;

        case SCIENTIFIC_NAME_INDEX:
            styleName = INDEX_ENTRY_STYLE;
            break;

        case BODY:
            styleName = "PrintPubBody";
            break;
        default:
            styleName = "PrintPubBody";
            break;
        }

        paragraph.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", styleName);

        if (element.getLabel() != null) {
            TextSpanElement label = contentDom.newOdfElement(TextSpanElement.class);
            label.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubBold");
            label.setTextContent(element.getLabel() + ": ");
            paragraph.appendChild(label);
        }

        for (PrintPubTextRunElement.Run run : element.getRuns()) {

            if (run.type == PrintPubTextRunElement.RunType.LINE_BREAK) {
                paragraph.appendChild(contentDom.newOdfElement(TextLineBreakElement.class));
                continue;
            } else if (run.type == PrintPubTextRunElement.RunType.DOT_LEADER) {
                // name␠␠[dotted tab]␠␠pages — at least two spaces on each side of the dots
                appendSpaces(paragraph, 2);
                paragraph.appendChild(contentDom.newOdfElement(TextTabElement.class));
                appendSpaces(paragraph, 2);
                continue;
            } else if (run.type == PrintPubTextRunElement.RunType.REFERENCE_MARK) {
                TextReferenceMarkElement mark = new TextReferenceMarkElement(contentDom);
                mark.setTextNameAttribute(run.uuid.toString());
                paragraph.appendChild(mark);
                continue;
            } else if (run.type == PrintPubTextRunElement.RunType.PAGE_REFERENCE) {
                // Must live inside the paragraph; LibreOffice resolves page numbers from
                // text:reference-ref → text:reference-mark (set in the body via REFERENCE_MARK).
                TextReferenceRefElement ref = new TextReferenceRefElement(contentDom);
                ref.setTextRefNameAttribute(run.uuid.toString());
                ref.setTextReferenceFormatAttribute("page");
                ref.setTextContent("1"); // placeholder; updated when opening / updating fields
                paragraph.appendChild(ref);
                continue;
            }

            TextSpanElement span = contentDom.newOdfElement(TextSpanElement.class);

            if (run.type == PrintPubTextRunElement.RunType.BOLD) {
                span.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubBold");
            } else if (run.type == PrintPubTextRunElement.RunType.ITALIC
                    || run.type == PrintPubTextRunElement.RunType.CDM_REFERENCE) {
                span.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubItalic");
            } else if (run.type == PrintPubTextRunElement.RunType.BOLD_ITALIC) {
                span.setAttributeNS(OdfDocumentNamespace.TEXT.getUri(), "text:style-name", "PrintPubBoldItalic");
            }

            span.setTextContent(run.text);
            paragraph.appendChild(span);
        }

        textRoot.appendChild(paragraph);
    }

    private void appendSpaces(TextPElement paragraph, int count) {
        TextSElement spaces = contentDom.newOdfElement(TextSElement.class);
        spaces.setTextCAttribute(count);
        paragraph.appendChild(spaces);
    }

    // =============================
    // Output
    // =============================

    @Override
    public byte[] getResultBytes() {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            document.save(out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Failed to serialize ODT document", e);
        }
    }

    @Override
    public String getTimestampedFileName() {
        return "printpub_" + System.currentTimeMillis() + ".odt";
    }
}