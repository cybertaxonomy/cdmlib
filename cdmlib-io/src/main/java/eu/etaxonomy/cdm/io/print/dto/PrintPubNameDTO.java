/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print.dto;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import eu.etaxonomy.cdm.strategy.cache.TaggedText;

/**
 * @author muellera
 * @since 11.09.2026
 */
public class PrintPubNameDTO {

    public UUID uuid;

    public List<TaggedText> taggedNameList;
    public String scientificName;

    public List<String> links = new ArrayList<>();
    public List<String> wfoIds = new ArrayList<>();
    public List<String> ipniIds = new ArrayList<>();

    /**
     * Configured name-relationship annotations appended after the printed name
     * in the body (e.g. {@code (non Earlier name Author)}), not in the index.
     */
    public List<TaggedText> nameRelationshipAnnotations = new ArrayList<>();

    /**
     * Original spellings from the name's nomenclatural source
     * ({@code nameUsedInSource}). Used for the scientific name index; page
     * backlinks reuse the corrected name's occurrence anchors.
     */
    public List<PrintPubNameDTO> originalSpellings = new ArrayList<>();

    /** Rank label for statistics (full label, not abbreviation), may be {@code null}. */
    public String rankLabel;

    /**
     * Rank order index (lower = higher rank). Used to sort rank-specific
     * statistics; {@code null} if unknown.
     */
    public Integer rankOrderIndex;

    public PrintPubTaxonHeadingLevel headingLevel = PrintPubTaxonHeadingLevel.LOWER;
}
