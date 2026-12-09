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

	/**
	 * Additional left indent for optionally indented synonym paragraphs
	 * (first line starts here; wraps start at this plus {@link #MARKER_HANGING_CM}).
	 */
	public static final String BLOCK_INDENT_CM = "0.8cm";

	/** {@link #BLOCK_INDENT_CM} in PDF points. */
	public static final float BLOCK_INDENT_PT = cmToPoints(0.8f);

	/** {@link #BLOCK_INDENT_CM} in Word twips. */
	public static final long BLOCK_INDENT_TWIPS = cmToTwips(0.8);

	/** Combined left indent for indented synonym paragraphs (block + marker hang). */
	public static final String BLOCK_PLUS_MARKER_CM = "1.25cm";

	/** {@link #BLOCK_PLUS_MARKER_CM} in PDF points. */
	public static final float BLOCK_PLUS_MARKER_PT = BLOCK_INDENT_PT + MARKER_HANGING_PT;

	/** {@link #BLOCK_PLUS_MARKER_CM} in Word twips. */
	public static final long BLOCK_PLUS_MARKER_TWIPS = BLOCK_INDENT_TWIPS + MARKER_HANGING_TWIPS;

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

	/**
	 * Left margin for block-indented type designations (first line at
	 * {@link #BLOCK_PLUS_MARKER_CM}, wraps at this value).
	 */
	public static final String TYPE_BLOCK_INDENT_LEFT_CM = "1.65cm";

	/** {@link #TYPE_BLOCK_INDENT_LEFT_CM} in PDF points. */
	public static final float TYPE_BLOCK_INDENT_LEFT_PT = BLOCK_PLUS_MARKER_PT + TYPE_CONTINUATION_PT;

	/** {@link #TYPE_BLOCK_INDENT_LEFT_CM} in Word twips. */
	public static final long TYPE_BLOCK_INDENT_LEFT_TWIPS = BLOCK_PLUS_MARKER_TWIPS + TYPE_CONTINUATION_TWIPS;

	// ---------- Vertical spacing (points; converters below for DOCX/ODT) ----------

	/** Space above a higher-rank taxon name. */
	public static final float TAXON_BEFORE_HIGHER_PT = 12f;

	/** Space above an intermediate-rank taxon name. */
	public static final float TAXON_BEFORE_INTERMEDIATE_PT = 9f;

	/** Space above a lower-rank taxon name. */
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

	/** Format a point value as an ODF centimetre length. */
	public static String pointsToCm(float points) {
		return String.format(Locale.ROOT, "%.3fcm", points / 28.3465f);
	}
}
