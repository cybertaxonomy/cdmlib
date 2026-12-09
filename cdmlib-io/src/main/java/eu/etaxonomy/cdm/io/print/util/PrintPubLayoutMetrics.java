/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print.util;

import java.util.Locale;

/**
 * Shared layout metrics for Print/Publication renderers.
 *
 * <p>
 * Homotypy markers ({@code =}, {@code ≡}, {@code −}) plus the following space
 * are excluded from wrap alignment: wrapped lines start under the first real
 * text of the line. All paragraphs whose first line sits at the same depth
 * share the same hanging offset.
 * </p>
 *
 * <p>
 * Vertical rhythm: space above a new taxon name must be clearly larger than
 * spacing between paragraphs within that taxon (synonyms, facts, types, body).
 * Values are shared across DOCX, ODT and PDF.
 * </p>
 */
public final class PrintPubLayoutMetrics {

	/**
	 * Hanging indent past a homotypy marker and its trailing space
	 * (approximately two characters; always &gt; one character).
	 */
	public static final String MARKER_HANGING_CM = "0.45cm";

	/** {@link #MARKER_HANGING_CM} in PDF points. */
	public static final float MARKER_HANGING_PT = cmToPoints(0.45f);

	/** {@link #MARKER_HANGING_CM} in Word twips. */
	public static final long MARKER_HANGING_TWIPS = cmToTwips(0.45);

	/** Generic block indent used for bibliography / fact hanging layouts. */
	public static final String BLOCK_INDENT_CM = "0.8cm";

	/** {@link #BLOCK_INDENT_CM} in PDF points. */
	public static final float BLOCK_INDENT_PT = cmToPoints(0.8f);

	/** {@link #BLOCK_INDENT_CM} in Word twips. */
	public static final long BLOCK_INDENT_TWIPS = cmToTwips(0.8);

	/**
	 * Extra indent for wrapped lines of indented type-designation paragraphs.
	 * First line aligns with the synonym wrap depth; continuation lines sit
	 * further right by this amount.
	 */
	public static final String TYPE_CONTINUATION_CM = "0.4cm";

	/** {@link #TYPE_CONTINUATION_CM} in PDF points. */
	public static final float TYPE_CONTINUATION_PT = cmToPoints(0.4f);

	/** {@link #TYPE_CONTINUATION_CM} in Word twips. */
	public static final long TYPE_CONTINUATION_TWIPS = cmToTwips(0.4);

	/**
	 * Left margin for indented type designations (first line at
	 * {@link #MARKER_HANGING_CM}, wraps at this value).
	 */
	public static final String TYPE_INDENT_LEFT_CM = "0.85cm";

	/** {@link #TYPE_INDENT_LEFT_CM} in PDF points. */
	public static final float TYPE_INDENT_LEFT_PT = MARKER_HANGING_PT + TYPE_CONTINUATION_PT;

	/** {@link #TYPE_INDENT_LEFT_CM} in Word twips. */
	public static final long TYPE_INDENT_LEFT_TWIPS = MARKER_HANGING_TWIPS + TYPE_CONTINUATION_TWIPS;

	// ---------- Typography (shared by DOCX / ODT / PDF) ----------

	/**
	 * Preferred document typeface for ODT/DOCX. PDF embeds Liberation Serif
	 * (metric-compatible Times substitute) for portable Unicode coverage.
	 */
	public static final String FONT_FAMILY = "Times New Roman";

	/** PDF embedded face (Liberation Serif); visually aligned with {@link #FONT_FAMILY}. */
	public static final String PDF_FONT_FAMILY = "Liberation Serif";

	/** Body / synonym / fact text. */
	public static final float BODY_FONT_PT = 12f;

	/** Accepted taxon name: family and above. */
	public static final float TAXON_FONT_HIGHER_PT = 18f;

	/** Accepted taxon name: below family, above species (e.g. genus). */
	public static final float TAXON_FONT_INTERMEDIATE_PT = 16f;

	/** Accepted taxon name: species and below (same as body). */
	public static final float TAXON_FONT_LOWER_PT = BODY_FONT_PT;

	/** OOXML {@code w:sz} half-points for body text. */
	public static final int BODY_FONT_HALF_POINTS = pointsToHalfPoints(BODY_FONT_PT);

	/** OOXML {@code w:sz} half-points for higher taxon names. */
	public static final int TAXON_FONT_HIGHER_HALF_POINTS = pointsToHalfPoints(TAXON_FONT_HIGHER_PT);

	/** OOXML half-points for intermediate taxon names. */
	public static final int TAXON_FONT_INTERMEDIATE_HALF_POINTS = pointsToHalfPoints(TAXON_FONT_INTERMEDIATE_PT);

	/** OOXML half-points for lower taxon names. */
	public static final int TAXON_FONT_LOWER_HALF_POINTS = pointsToHalfPoints(TAXON_FONT_LOWER_PT);

	/** ODT font-size for body text. */
	public static final String BODY_FONT_PT_STR = pointsToPt(BODY_FONT_PT);

	/** ODT font-size for higher taxon names. */
	public static final String TAXON_FONT_HIGHER_PT_STR = pointsToPt(TAXON_FONT_HIGHER_PT);

	/** ODT font-size for intermediate taxon names. */
	public static final String TAXON_FONT_INTERMEDIATE_PT_STR = pointsToPt(TAXON_FONT_INTERMEDIATE_PT);

	/** ODT font-size for lower taxon names. */
	public static final String TAXON_FONT_LOWER_PT_STR = pointsToPt(TAXON_FONT_LOWER_PT);

	/**
	 * Section header sizes for levels 1–6 (points). Level 1 matches / exceeds the
	 * family taxon size so titles like "Taxonomic Hierarchy" stay prominent.
	 */
	public static final float[] SECTION_HEADING_FONT_PT = { 20f, 16f, 14f, 12f, 11f, 10f };

	/** OOXML {@code w:sz} half-points for section header levels 1–6. */
	public static final int[] SECTION_HEADING_HALF_POINTS = {
			pointsToHalfPoints(SECTION_HEADING_FONT_PT[0]),
			pointsToHalfPoints(SECTION_HEADING_FONT_PT[1]),
			pointsToHalfPoints(SECTION_HEADING_FONT_PT[2]),
			pointsToHalfPoints(SECTION_HEADING_FONT_PT[3]),
			pointsToHalfPoints(SECTION_HEADING_FONT_PT[4]),
			pointsToHalfPoints(SECTION_HEADING_FONT_PT[5])
	};

	/** Point size for a 1-based section header level (clamped to 1–6). */
	public static float sectionHeadingFontPt(int level) {
		int index = Math.max(1, Math.min(6, level)) - 1;
		return SECTION_HEADING_FONT_PT[index];
	}

	/** OOXML half-points for a 1-based section header level (clamped to 1–6). */
	public static int sectionHeadingHalfPoints(int level) {
		int index = Math.max(1, Math.min(6, level)) - 1;
		return SECTION_HEADING_HALF_POINTS[index];
	}

	// ---------- Vertical spacing (points; converters below for DOCX/ODT) ----------

	/** Space above a higher-rank taxon name (family+). */
	public static final float TAXON_BEFORE_HIGHER_PT = 16f;

	/** Space above an intermediate-rank taxon name (genus etc.). */
	public static final float TAXON_BEFORE_INTERMEDIATE_PT = 10f;

	/** Space above a lower-rank taxon name (species and below). */
	public static final float TAXON_BEFORE_LOWER_PT = 7f;

	/** Space after content paragraphs (within a taxon and below taxon names). */
	public static final float CONTENT_AFTER_PT = 2f;

	/** Space after scientific-name index entries. */
	public static final float INDEX_AFTER_PT = 1.5f;

	/** OOXML {@code w:before}/{@code w:after} for higher taxon names (twips). */
	public static final long TAXON_BEFORE_HIGHER_TWIPS = pointsToTwips(TAXON_BEFORE_HIGHER_PT);

	/** OOXML spacing before intermediate taxon names (twips). */
	public static final long TAXON_BEFORE_INTERMEDIATE_TWIPS = pointsToTwips(TAXON_BEFORE_INTERMEDIATE_PT);

	/** OOXML spacing before lower taxon names (twips). */
	public static final long TAXON_BEFORE_LOWER_TWIPS = pointsToTwips(TAXON_BEFORE_LOWER_PT);

	/** OOXML spacing after content paragraphs (twips). */
	public static final long CONTENT_AFTER_TWIPS = pointsToTwips(CONTENT_AFTER_PT);

	/** OOXML spacing after index entries (twips). */
	public static final long INDEX_AFTER_TWIPS = pointsToTwips(INDEX_AFTER_PT);

	/**
	 * OOXML single line spacing ({@code w:line} with {@code w:lineRule="auto"}):
	 * 240 = 1.0 line, 360 = 1.5 lines.
	 */
	public static final long DOCX_SINGLE_LINE = 240L;

	/** ODT margin above higher taxon names. */
	public static final String TAXON_BEFORE_HIGHER_CM = pointsToCm(TAXON_BEFORE_HIGHER_PT);

	/** ODT margin above intermediate taxon names. */
	public static final String TAXON_BEFORE_INTERMEDIATE_CM = pointsToCm(TAXON_BEFORE_INTERMEDIATE_PT);

	/** ODT margin above lower taxon names. */
	public static final String TAXON_BEFORE_LOWER_CM = pointsToCm(TAXON_BEFORE_LOWER_PT);

	/** ODT margin below content / taxon paragraphs. */
	public static final String CONTENT_AFTER_CM = pointsToCm(CONTENT_AFTER_PT);

	/** ODT margin below index entries. */
	public static final String INDEX_AFTER_CM = pointsToCm(INDEX_AFTER_PT);

	private PrintPubLayoutMetrics() {
	}

	private static float cmToPoints(float cm) {
		return cm * 28.3465f;
	}

	private static long cmToTwips(double cm) {
		return Math.round(cm * 567.0);
	}

	/** OOXML paragraph spacing units: twentieths of a point (twips). */
	public static long pointsToTwips(float points) {
		return Math.round(points * 20f);
	}

	/** OOXML font size units: half-points ({@code w:sz}). */
	public static int pointsToHalfPoints(float points) {
		return Math.round(points * 2f);
	}

	/** Format a point value as an ODF/CSS point length. */
	public static String pointsToPt(float points) {
		if (points == Math.rint(points)) {
			return String.format(Locale.ROOT, "%.0fpt", points);
		}
		return String.format(Locale.ROOT, "%.1fpt", points);
	}

	/** Format a point value as an ODF centimetre length. */
	public static String pointsToCm(float points) {
		return String.format(Locale.ROOT, "%.3fcm", points / 28.3465f);
	}
}
