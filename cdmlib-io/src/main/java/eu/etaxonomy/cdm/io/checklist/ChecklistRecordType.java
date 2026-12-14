/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import eu.etaxonomy.cdm.model.taxon.TaxonRelationshipType;

/**
 * Value of the RecordType column distinguishing accepted taxa, synonyms and related names.
 *
 * @author muellera
 * @since 14.12.2026
 */
public enum ChecklistRecordType {

    ACCEPTED("accepted"),
    SYNONYM("synonym"),
    MISAPPLIED_NAME("misapplied name"),
    PRO_PARTE_MISAPPLIED_NAME("pro parte misapplied name"),
    PARTIAL_MISAPPLIED_NAME("partial misapplied name"),
    PRO_PARTE_SYNONYM("pro parte synonym"),
    PARTIAL_SYNONYM("partial synonym");

    private final String label;

    private ChecklistRecordType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    public static ChecklistRecordType fromRelationshipType(TaxonRelationshipType type) {
        if (type == null) {
            return null;
        }
        if (type.isAnyMisappliedName()) {
            if (type.isProParte()) {
                return PRO_PARTE_MISAPPLIED_NAME;
            }
            if (type.isPartial()) {
                return PARTIAL_MISAPPLIED_NAME;
            }
            return MISAPPLIED_NAME;
        }
        if (type.isAnySynonym()) {
            if (type.isProParte()) {
                return PRO_PARTE_SYNONYM;
            }
            if (type.isPartial()) {
                return PARTIAL_SYNONYM;
            }
        }
        return null;
    }

    public boolean isRelatedName() {
        return this != ACCEPTED && this != SYNONYM;
    }
}
