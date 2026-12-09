/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import eu.etaxonomy.cdm.model.common.RelationshipBase.Direction;
import eu.etaxonomy.cdm.model.name.NameRelationshipType;

/**
 * Rule for appending a related name after a printed taxon name, e.g.
 * {@code (non Earlier name Author)}.
 * <p>
 * {@link #annotatedSide} selects which end of the relationship receives the
 * annotation; the opposite name is shown after {@link #label}.
 * For later / treated-as-later homonyms the later name is {@code relatedFrom},
 * so the default is {@link Direction#relatedFrom} with label {@code "non"}.
 */
public class PrintPubNameRelationshipDisplay implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID relationshipTypeUuid;
    private Direction annotatedSide = Direction.relatedFrom;
    private String label = "non";

    public PrintPubNameRelationshipDisplay() {
    }

    public PrintPubNameRelationshipDisplay(UUID relationshipTypeUuid, Direction annotatedSide, String label) {
        this.relationshipTypeUuid = relationshipTypeUuid;
        this.annotatedSide = annotatedSide == null ? Direction.relatedFrom : annotatedSide;
        this.label = label == null || label.isBlank() ? "non" : label.trim();
    }

    public static PrintPubNameRelationshipDisplay of(UUID relationshipTypeUuid, Direction annotatedSide,
            String label) {
        return new PrintPubNameRelationshipDisplay(relationshipTypeUuid, annotatedSide, label);
    }

    /**
     * Default PrintPub rules: later homonym and treated-as-later homonym shown as
     * {@code (non …)} on the later / treated-as-later name.
     */
    public static List<PrintPubNameRelationshipDisplay> defaultHomonymDisplays() {
        List<PrintPubNameRelationshipDisplay> defaults = new ArrayList<>(2);
        defaults.add(of(NameRelationshipType.uuidLaterHomonym, Direction.relatedFrom, "non"));
        defaults.add(of(NameRelationshipType.uuidTreatedAsLaterHomonym, Direction.relatedFrom, "non"));
        return defaults;
    }

    public UUID getRelationshipTypeUuid() {
        return relationshipTypeUuid;
    }

    public void setRelationshipTypeUuid(UUID relationshipTypeUuid) {
        this.relationshipTypeUuid = relationshipTypeUuid;
    }

    public Direction getAnnotatedSide() {
        return annotatedSide == null ? Direction.relatedFrom : annotatedSide;
    }

    public void setAnnotatedSide(Direction annotatedSide) {
        this.annotatedSide = annotatedSide == null ? Direction.relatedFrom : annotatedSide;
    }

    public String getLabel() {
        return label == null || label.isBlank() ? "non" : label;
    }

    public void setLabel(String label) {
        this.label = label == null || label.isBlank() ? "non" : label.trim();
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof PrintPubNameRelationshipDisplay)) {
            return false;
        }
        PrintPubNameRelationshipDisplay other = (PrintPubNameRelationshipDisplay) obj;
        return Objects.equals(relationshipTypeUuid, other.relationshipTypeUuid)
                && getAnnotatedSide() == other.getAnnotatedSide()
                && Objects.equals(getLabel(), other.getLabel());
    }

    @Override
    public int hashCode() {
        return Objects.hash(relationshipTypeUuid, getAnnotatedSide(), getLabel());
    }
}
