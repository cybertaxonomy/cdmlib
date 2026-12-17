/**
* Copyright (C) 2007 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.filter;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import eu.etaxonomy.cdm.filter.LogicFilter.Op;
import eu.etaxonomy.cdm.filter.TaxonNodeFilter.TaxonNodeFilterSortMode;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;

/**
 * Builder for immutable {@link TaxonNodeFilter} instances.
 * Prefer {@link TaxonNodeFilter#builder()} or {@link TaxonNodeFilter#toBuilder()}
 * as entry points.
 *
 * @author a.mueller
 */
public final class TaxonNodeFilterBuilder {

    private final List<LogicFilter<TaxonNode>> subtrees = new ArrayList<>();
    private final List<LogicFilter<TaxonNode>> taxonNodes = new ArrayList<>();
    private Set<Integer> taxonNodeIds = new HashSet<>();
    private final List<LogicFilter<Classification>> classifications = new ArrayList<>();
    private final List<LogicFilter<Taxon>> taxa = new ArrayList<>();
    private LogicFilter<Rank> rankMin = null;
    private LogicFilter<Rank> rankMax = null;

    private final List<LogicFilter<NamedArea>> areaFilter = new ArrayList<>();
    private final List<LogicFilter<PresenceAbsenceTerm>> distributionStatusFilter = new ArrayList<>();

    private boolean includeAbsentDistributions = false;
    private boolean propagateDistributionToHigherTaxa = true;
    private boolean includeRootNodes = false;
    private boolean includeUnpublished = false;
    private TaxonNodeFilterSortMode sortMode = null;

    TaxonNodeFilterBuilder() {
    }

    TaxonNodeFilterBuilder(TaxonNodeFilter source) {
        this.subtrees.addAll(source.subtrees());
        this.taxonNodes.addAll(source.taxonNodes());
        this.taxonNodeIds = new HashSet<>(source.taxonNodeIds());
        this.classifications.addAll(source.classifications());
        this.taxa.addAll(source.taxa());
        this.rankMin = source.rankMin();
        this.rankMax = source.rankMax();
        this.areaFilter.addAll(source.areaFilter());
        this.distributionStatusFilter.addAll(source.distributionStatusFilter());
        this.includeAbsentDistributions = source.includeAbsentDistributions();
        this.propagateDistributionToHigherTaxa = source.propagateDistributionToHigherTaxa();
        this.includeRootNodes = source.includeRootNodes();
        this.includeUnpublished = source.includeUnpublished();
        this.sortMode = source.sortMode();
    }

    public TaxonNodeFilterBuilder orSubtree(TaxonNode taxonNode) {
        subtrees.add(new LogicFilter<>(taxonNode, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder notSubtree(TaxonNode taxonNode) {
        subtrees.add(new LogicFilter<>(taxonNode, Op.NOT));
        return this;
    }

    public TaxonNodeFilterBuilder notSubtree(UUID taxonNodeUuid) {
        subtrees.add(new LogicFilter<>(TaxonNode.class, taxonNodeUuid, Op.NOT));
        return this;
    }

    public TaxonNodeFilterBuilder orSubtree(UUID taxonNodeUuid) {
        subtrees.add(new LogicFilter<>(TaxonNode.class, taxonNodeUuid, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orSubtrees(Collection<UUID> subtreeUuids) {
        subtreeUuids.forEach(u -> orSubtree(u));
        return this;
    }

    /**
     * Adds a single {@link TaxonNode} to the filter.<BR><BR>
     * NOTE: this adds only the node to the filter, not it's children!
     */
    public TaxonNodeFilterBuilder orTaxonNode(TaxonNode taxonNode) {
        taxonNodes.add(new LogicFilter<>(taxonNode, Op.OR));
        return this;
    }

    /**
     * Adds a single {@link TaxonNode} to the filter.<BR><BR>
     * NOTE: this adds only the node to the filter, not it's children!
     */
    public TaxonNodeFilterBuilder orTaxonNode(UUID uuid) {
        taxonNodes.add(new LogicFilter<>(TaxonNode.class, uuid, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orTaxonNodes(Collection<UUID> taxonNodeUuids) {
        taxonNodeUuids.forEach(u -> orTaxonNode(u));
        return this;
    }

    /**
     * Returns a copy with the given potential parent node IDs for area propagation.
     * NOTE: for internal use together with area filter only.
     *
     * @deprecated might become protected in future
     */
    @Deprecated
    public TaxonNodeFilterBuilder potentialParentNodeIdsForArea(Set<Integer> potentialParentIds) {
        this.taxonNodeIds = potentialParentIds == null
                ? new HashSet<>()
                : new HashSet<>(potentialParentIds);
        return this;
    }

    public TaxonNodeFilterBuilder notTaxonNode(TaxonNode taxonNode) {
        taxonNodes.add(new LogicFilter<>(taxonNode, Op.NOT));
        return this;
    }

    public TaxonNodeFilterBuilder andTaxonNode(TaxonNode taxonNode) {
        taxonNodes.add(new LogicFilter<>(taxonNode, Op.AND));
        return this;
    }

    public TaxonNodeFilterBuilder orTaxon(Taxon taxon) {
        taxa.add(new LogicFilter<>(taxon, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orTaxon(UUID uuid) {
        taxa.add(new LogicFilter<>(Taxon.class, uuid, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orTaxa(Collection<UUID> taxonUuids) {
        taxonUuids.forEach(u -> orTaxon(u));
        return this;
    }

    public TaxonNodeFilterBuilder orArea(UUID uuid) {
        areaFilter.add(new LogicFilter<>(NamedArea.class, uuid, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orArea(NamedArea area) {
        areaFilter.add(new LogicFilter<>(area, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orAreas(Collection<UUID> areaUuids) {
        areaUuids.forEach(u -> orArea(u));
        return this;
    }

    public TaxonNodeFilterBuilder rankMin(Rank rankMin) {
        this.rankMin = rankMin == null ? null : new LogicFilter<>(rankMin, Op.AND);
        return this;
    }

    public TaxonNodeFilterBuilder rankMin(UUID rankMinUuid) {
        this.rankMin = rankMinUuid == null ? null : new LogicFilter<>(Rank.class, rankMinUuid, Op.AND);
        return this;
    }

    public TaxonNodeFilterBuilder rankMax(Rank rankMax) {
        this.rankMax = rankMax == null ? null : new LogicFilter<>(rankMax, Op.AND);
        return this;
    }

    public TaxonNodeFilterBuilder rankMax(UUID rankMaxUuid) {
        this.rankMax = rankMaxUuid == null ? null : new LogicFilter<>(Rank.class, rankMaxUuid, Op.AND);
        return this;
    }

    public TaxonNodeFilterBuilder orClassification(Classification classification) {
        classifications.add(new LogicFilter<>(classification, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orClassification(UUID uuid) {
        classifications.add(new LogicFilter<>(Classification.class, uuid, Op.OR));
        return this;
    }

    public TaxonNodeFilterBuilder orClassifications(Collection<UUID> classificationUuids) {
        classificationUuids.forEach(u -> orClassification(u));
        return this;
    }

    public TaxonNodeFilterBuilder notTaxon(Taxon taxon) {
        taxa.add(new LogicFilter<>(taxon, Op.NOT));
        return this;
    }

    public TaxonNodeFilterBuilder includeUnpublished(boolean includeUnpublished) {
        this.includeUnpublished = includeUnpublished;
        return this;
    }

    public TaxonNodeFilterBuilder includeRootNodes(boolean includeRootNodes) {
        this.includeRootNodes = includeRootNodes;
        return this;
    }

    public TaxonNodeFilterBuilder sortMode(TaxonNodeFilterSortMode sortMode) {
        this.sortMode = sortMode;
        return this;
    }

    public TaxonNodeFilterBuilder includeAbsentDistributions(boolean includeAbsentDistributions) {
        this.includeAbsentDistributions = includeAbsentDistributions;
        return this;
    }

    public TaxonNodeFilterBuilder propagateDistributionToHigherTaxa(boolean propagateDistributionToHigherTaxa) {
        this.propagateDistributionToHigherTaxa = propagateDistributionToHigherTaxa;
        return this;
    }

    public TaxonNodeFilterBuilder clearSubtrees() {
        subtrees.clear();
        return this;
    }

    public TaxonNodeFilterBuilder clearAreas() {
        areaFilter.clear();
        return this;
    }

    public TaxonNodeFilterBuilder clearTaxonNodes() {
        taxonNodes.clear();
        return this;
    }

    public TaxonNodeFilterBuilder clearClassifications() {
        classifications.clear();
        return this;
    }

    public TaxonNodeFilterBuilder clearTaxa() {
        taxa.clear();
        return this;
    }

    public TaxonNodeFilterBuilder clearRanks() {
        rankMin = null;
        rankMax = null;
        return this;
    }

    public TaxonNodeFilterBuilder clearDistributionStatus() {
        distributionStatusFilter.clear();
        return this;
    }

    public TaxonNodeFilter build() {
        return new TaxonNodeFilter(List.copyOf(subtrees),
                List.copyOf(taxonNodes),
                Set.copyOf(taxonNodeIds),
                List.copyOf(classifications),
                List.copyOf(taxa),
                rankMin,
                rankMax,
                List.copyOf(areaFilter),
                List.copyOf(distributionStatusFilter),
                includeAbsentDistributions,
                propagateDistributionToHigherTaxa,
                includeRootNodes,
                includeUnpublished,
                sortMode
                );
    }
}
