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

import eu.etaxonomy.cdm.strategy.cache.TaggedText;

/**
 * Misapplied name, pro parte / partial synonym, or other concept relation
 * formatted for the synonymy section (via {@code TaxonRelationshipFormatter}).
 */
public class PrintPubConceptRelationDTO {

    public enum Kind {
        MISAPPLIED,
        PRO_PARTE
    }

    /** Related name (for index backlinks / appendix). Never {@code null}. */
    public PrintPubNameDTO nameDTO = new PrintPubNameDTO();

    /** Full formatted relation label including symbol, sensu/sec, etc. */
    public List<TaggedText> taggedLabel = new ArrayList<>();

    /** Distinguishes misapplied names from pro parte / partial synonyms. */
    public Kind kind;
}
