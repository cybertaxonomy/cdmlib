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
 * Rule for appending related names after a printed taxon name.
 * <p>
 * Related names that share the same {@link #label} /
 * {@link #continuationLabel} phrase are rendered in one parenthesis, e.g.
 * {@code (non A nec B nec C)}. {@link #annotatedSide} selects which end of the
 * relationship receives the annotation; the opposite name is listed.
 * For later / treated-as-later homonyms the later name is {@code relatedFrom}.
 */
public class PrintPubNameRelationshipDisplay implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String DEFAULT_LABEL = "non";
    public static final String DEFAULT_CONTINUATION_LABEL = "nec";

    private UUID relationshipTypeUuid;
    private Direction annotatedSide = Direction.relatedFrom;
    private String label = DEFAULT_LABEL;
    private String continuationLabel = DEFAULT_CONTINUATION_LABEL;

    public PrintPubNameRelationshipDisplay() {
    }

    public PrintPubNameRelationshipDisplay(UUID relationshipTypeUuid, Direction annotatedSide, String label) {
        this(relationshipTypeUuid, annotatedSide, label, DEFAULT_CONTINUATION_LABEL);
    }

    public PrintPubNameRelationshipDisplay(UUID relationshipTypeUuid, Direction annotatedSide, String label,
            String continuationLabel) {
        this.relationshipTypeUuid = relationshipTypeUuid;
        this.annotatedSide = annotatedSide == null ? Direction.relatedFrom : annotatedSide;
        this.label = normalizeLabel(label, DEFAULT_LABEL);
        this.continuationLabel = normalizeLabel(continuationLabel, DEFAULT_CONTINUATION_LABEL);
    }

    public static PrintPubNameRelationshipDisplay of(UUID relationshipTypeUuid, Direction annotatedSide,
            String label) {
        return new PrintPubNameRelationshipDisplay(relationshipTypeUuid, annotatedSide, label);
    }

    /**
     * Default PrintPub rules: later / treated-as-later homonym and unspecific
     * {@code non} share one {@code (non … nec …)} annotation on the
     * {@code relatedFrom} name (one direction only for now).
     */
    public static List<PrintPubNameRelationshipDisplay> defaultHomonymDisplays() {
        List<PrintPubNameRelationshipDisplay> defaults = new ArrayList<>(3);
        defaults.add(of(NameRelationshipType.uuidLaterHomonym, Direction.relatedFrom, DEFAULT_LABEL));
        defaults.add(of(NameRelationshipType.uuidTreatedAsLaterHomonym, Direction.relatedFrom, DEFAULT_LABEL));
        defaults.add(of(NameRelationshipType.uuidNonUnspecific, Direction.relatedFrom, DEFAULT_LABEL));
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
        return normalizeLabel(label, DEFAULT_LABEL);
    }

    public void setLabel(String label) {
        this.label = normalizeLabel(label, DEFAULT_LABEL);
    }

    /**
     * Connector between the second and further related names inside the same
     * parenthesis (default {@code nec}).
     */
    public String getContinuationLabel() {
        return normalizeLabel(continuationLabel, DEFAULT_CONTINUATION_LABEL);
    }

    public void setContinuationLabel(String continuationLabel) {
        this.continuationLabel = normalizeLabel(continuationLabel, DEFAULT_CONTINUATION_LABEL);
    }

    private static String normalizeLabel(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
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
                && Objects.equals(getLabel(), other.getLabel())
                && Objects.equals(getContinuationLabel(), other.getContinuationLabel());
    }

    @Override
    public int hashCode() {
        return Objects.hash(relationshipTypeUuid, getAnnotatedSide(), getLabel(), getContinuationLabel());
    }
}
