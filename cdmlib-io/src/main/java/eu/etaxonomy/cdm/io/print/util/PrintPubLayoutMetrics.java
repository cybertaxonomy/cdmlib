/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print.util;

/**
 * Shared layout metrics for Print/Publication renderers.
 *
 * <p>
 * Homotypy markers ({@code =}, {@code ≡}, {@code −}) plus the following space
 * are excluded from wrap alignment: wrapped lines start under the first real
 * text of the line. All paragraphs whose first line sits at the same depth
 * share the same hanging offset.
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
	 * Indented type-designation paragraphs use {@link #MARKER_HANGING_CM} flat
	 * (same depth as the 2nd / wrapped synonym line).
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

	private PrintPubLayoutMetrics() {
	}

	private static float cmToPoints(float cm) {
		return cm * 28.3465f;
	}

	private static long cmToTwips(double cm) {
		return Math.round(cm * 567.0);
	}
}
