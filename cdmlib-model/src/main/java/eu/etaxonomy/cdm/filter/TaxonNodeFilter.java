/**
* Copyright (C) 2007 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.filter;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import eu.etaxonomy.cdm.compare.taxon.TaxonNodeSortMode;
import eu.etaxonomy.cdm.filter.LogicFilter.Op;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;

/**
 * Immutable configuration for filtering taxon nodes. This filter defines a set
 * of {@link TaxonNode}s and can be used for searching and filtering data.
 * <p>
 * Create or change instances via {@link #builder()}, {@link #toBuilder()},
 * {@link #clone()}, or the {@code New*} factory methods.
 *
 * @author a.mueller
 */
public record TaxonNodeFilter(

        List<LogicFilter<TaxonNode>> subtrees,
        List<LogicFilter<TaxonNode>> taxonNodes,
        Set<Integer> taxonNodeIds,

        List<LogicFilter<Classification>> classifications,

        List<LogicFilter<Taxon>> taxa,
        LogicFilter<Rank> rankMin,
        LogicFilter<Rank> rankMax,
        List<LogicFilter<NamedArea>> areaFilter,
        List<LogicFilter<PresenceAbsenceTerm>> distributionStatusFilter,

        boolean includeAbsentDistributions,
        boolean propagateDistributionToHigherTaxa,
        boolean includeRootNodes,

        boolean includeUnpublished,

        TaxonNodeFilterSortMode sortMode


        ) implements Serializable, Cloneable {

    private static final long serialVersionUID = 2292886683987183999L;

    public enum TaxonNodeFilterSortMode {
        ID("tn.id", null),
        TREEINDEX("tn.treeIndex", null),
        TREEINDEX_DESC("tn.treeIndex DESC", null),
        ALPHABETIC("tn.treeIndex", TaxonNodeSortMode.AlphabeticalOrder),
        ALPHABETIC_WITH_RANK("tn.treeIndex", TaxonNodeSortMode.RankAndAlphabeticalOrder),
        // TODO NATURAL not yet supported as retrieving the taxon node's sortindex is difficult
        // (check with SortableTaxonNodeQueryResult for how to implement if it works there
//        NATURAL("tn.treeIndex", TaxonNodeSortMode.NaturalOrder)
        ;

        private final String hql;
        private final boolean isTaxonomic;
        private final TaxonNodeSortMode baseSortMode;

        private TaxonNodeFilterSortMode(String hql, TaxonNodeSortMode baseSortMode) {
            this.hql = hql;
            this.baseSortMode = baseSortMode;
            this.isTaxonomic = baseSortMode != null;
        }

        public String getHql() {
            return hql;
        }

        public boolean isTaxonomic() {
            return isTaxonomic;
        }

        public TaxonNodeSortMode getBaseSortMode() {
            return baseSortMode;
        }
    }

    // ************************ FACTORY ***************************/

    public static Builder builder() {
        return new Builder();
    }

    // ********************** copy / clone *****************************/

    /**
     * Returns a builder pre-filled with this filter's state.
     */
    public Builder toBuilder() {
        return new Builder(this);
    }

    /**
     * Returns a deep-enough copy of this filter (lists/sets copied; {@link LogicFilter}
     * instances are shared as they are treated as immutable values).
     */
    @Override
    public TaxonNodeFilter clone() {
        return toBuilder().build();
    }

    // ********************** getters *****************************/

    public List<LogicFilter<TaxonNode>> getSubtreeFilter() {
        return List.copyOf(subtrees);
    }

    public List<LogicFilter<TaxonNode>> getTaxonNodesFilter() {
        return List.copyOf(taxonNodes);
    }

    public Set<Integer> getPotentialParentNodeIdsForArea() {
        return Set.copyOf(taxonNodeIds);
    }

    public List<LogicFilter<Classification>> getClassificationFilter() {
        return List.copyOf(classifications);
    }

    public List<LogicFilter<Taxon>> getTaxonFilter() {
        return List.copyOf(taxa);
    }

    public List<LogicFilter<NamedArea>> getAreaFilter() {
        return List.copyOf(areaFilter);
    }

    public List<LogicFilter<PresenceAbsenceTerm>> getDistributionStatusFilter() {
        return List.copyOf(distributionStatusFilter);
    }

    public LogicFilter<Rank> getRankMax() {
        return rankMax;
    }

    public LogicFilter<Rank> getRankMin() {
        return rankMin;
    }

    public boolean isIncludeUnpublished() {
        return includeUnpublished;
    }

    /**
     * If <code>true</code> the result will include the root node of
     * a classification.
     * Note: As a root node per se has no taxon all filters with filter
     * on taxon related data have no effect for the root node. If the
     * root node is returned only depends on the
     * {@link TaxonNodeFilter#isIncludeRootNodes() includeRootNodes}
     * parameter.
     */
    public boolean isIncludeRootNodes() {
        return includeRootNodes;
    }

    public boolean hasClassificationFilter() {
        return !getClassificationFilter().isEmpty();
    }

    public boolean hasSubtreeFilter() {
        return !getSubtreeFilter().isEmpty();
    }

    public boolean hasAreaFilter() {
        return !getAreaFilter().isEmpty();
    }

    public TaxonNodeFilterSortMode getSortMode() {
        return sortMode;
    }

    public TaxonNodeSortMode getBaseSortMode() {
        return this.sortMode.getBaseSortMode();
    }

    public boolean hasTaxonomicSortMode() {
        return this.sortMode != null && this.sortMode.isTaxonomic();
    }

    public boolean isIncludeAbsentDistributions() {
        return includeAbsentDistributions;
    }

    public boolean isPropagateDistributionToHigherTaxa() {
        return propagateDistributionToHigherTaxa;
    }

    // ************************** toString / equals *****************************/

    @Override
    public String toString() {
        return "TaxonNodeFilter [subtrees=" + subtrees + ", taxonNodes=" + taxonNodes + ", classifications="
                + classifications + ", taxa=" + taxa + ", rankMin=" + rankMin + ", rankMax=" + rankMax + ", areaFilter="
                + areaFilter + ", distributionStatusFilter=" + distributionStatusFilter + ", includeRootNodes="
                + includeRootNodes + ", includeUnpublished=" + includeUnpublished + ", sortMode=" + sortMode + "]";
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof TaxonNodeFilter)) {
            return false;
        }
        TaxonNodeFilter other = (TaxonNodeFilter) obj;
        return includeAbsentDistributions == other.includeAbsentDistributions
                && propagateDistributionToHigherTaxa == other.propagateDistributionToHigherTaxa
                && includeRootNodes == other.includeRootNodes
                && includeUnpublished == other.includeUnpublished
                && Objects.equals(subtrees, other.subtrees)
                && Objects.equals(taxonNodes, other.taxonNodes)
                && Objects.equals(taxonNodeIds, other.taxonNodeIds)
                && Objects.equals(classifications, other.classifications)
                && Objects.equals(taxa, other.taxa)
                && Objects.equals(rankMin, other.rankMin)
                && Objects.equals(rankMax, other.rankMax)
                && Objects.equals(areaFilter, other.areaFilter)
                && Objects.equals(distributionStatusFilter, other.distributionStatusFilter)
                && sortMode == other.sortMode;
    }

    @Override
    public int hashCode() {
        return Objects.hash(subtrees, taxonNodes, taxonNodeIds, classifications, taxa, rankMin, rankMax, areaFilter,
                distributionStatusFilter, includeAbsentDistributions, propagateDistributionToHigherTaxa,
                includeRootNodes, includeUnpublished, sortMode);
    }

    // ************************** Builder *****************************/

    public static final class Builder {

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
        private boolean propagateDistributionToHigherTaxa = false;
        private boolean includeRootNodes = false;
        private boolean includeUnpublished = false;
        private TaxonNodeFilterSortMode sortMode = null;

        private Builder() {
        }

        private Builder(TaxonNodeFilter source) {
            this.subtrees.addAll(source.subtrees);
            this.taxonNodes.addAll(source.taxonNodes);
            this.taxonNodeIds = new HashSet<>(source.taxonNodeIds);
            this.classifications.addAll(source.classifications);
            this.taxa.addAll(source.taxa);
            this.rankMin = source.rankMin;
            this.rankMax = source.rankMax;
            this.areaFilter.addAll(source.areaFilter);
            this.distributionStatusFilter.addAll(source.distributionStatusFilter);
            this.includeAbsentDistributions = source.includeAbsentDistributions;
            this.propagateDistributionToHigherTaxa = source.propagateDistributionToHigherTaxa;
            this.includeRootNodes = source.includeRootNodes;
            this.includeUnpublished = source.includeUnpublished;
            this.sortMode = source.sortMode;
        }

        public Builder orSubtree(TaxonNode taxonNode) {
            subtrees.add(new LogicFilter<>(taxonNode, Op.OR));
            return this;
        }

        public Builder notSubtree(TaxonNode taxonNode) {
            subtrees.add(new LogicFilter<>(taxonNode, Op.NOT));
            return this;
        }

        public Builder notSubtree(UUID taxonNodeUuid) {
            subtrees.add(new LogicFilter<>(TaxonNode.class, taxonNodeUuid, Op.NOT));
            return this;
        }

        public Builder orSubtree(UUID taxonNodeUuid) {
            subtrees.add(new LogicFilter<>(TaxonNode.class, taxonNodeUuid, Op.OR));
            return this;
        }

        public Builder orSubtrees(Collection<UUID> subtreeUuids) {
            subtreeUuids.forEach(u -> orSubtree(u));
            return this;
        }

        /**
         * Adds a single {@link TaxonNode} to the filter.<BR><BR>
         * NOTE: this adds only the node to the filter, not it's children!
         */
        public Builder orTaxonNode(TaxonNode taxonNode) {
            taxonNodes.add(new LogicFilter<>(taxonNode, Op.OR));
            return this;
        }

        /**
         * Adds a single {@link TaxonNode} to the filter.<BR><BR>
         * NOTE: this adds only the node to the filter, not it's children!
         */
        public Builder orTaxonNode(UUID uuid) {
            taxonNodes.add(new LogicFilter<>(TaxonNode.class, uuid, Op.OR));
            return this;
        }

        public Builder orTaxonNodes(Collection<UUID> taxonNodeUuids) {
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
        public Builder potentialParentNodeIdsForArea(Set<Integer> potentialParentIds) {
            this.taxonNodeIds = potentialParentIds == null
                    ? new HashSet<>()
                    : new HashSet<>(potentialParentIds);
            return this;
        }

        public Builder notTaxonNode(TaxonNode taxonNode) {
            taxonNodes.add(new LogicFilter<>(taxonNode, Op.NOT));
            return this;
        }

        public Builder andTaxonNode(TaxonNode taxonNode) {
            taxonNodes.add(new LogicFilter<>(taxonNode, Op.AND));
            return this;
        }

        public Builder orTaxon(Taxon taxon) {
            taxa.add(new LogicFilter<>(taxon, Op.OR));
            return this;
        }

        public Builder orTaxon(UUID uuid) {
            taxa.add(new LogicFilter<>(Taxon.class, uuid, Op.OR));
            return this;
        }

        public Builder orTaxa(Collection<UUID> taxonUuids) {
            taxonUuids.forEach(u -> orTaxon(u));
            return this;
        }

        public Builder orArea(UUID uuid) {
            areaFilter.add(new LogicFilter<>(NamedArea.class, uuid, Op.OR));
            return this;
        }

        public Builder orArea(NamedArea area) {
            areaFilter.add(new LogicFilter<>(area, Op.OR));
            return this;
        }

        public Builder orAreas(Collection<UUID> areaUuids) {
            areaUuids.forEach(u -> orArea(u));
            return this;
        }

        public Builder rankMin(Rank rankMin) {
            this.rankMin = rankMin == null ? null : new LogicFilter<>(rankMin, Op.AND);
            return this;
        }

        public Builder rankMin(UUID rankMinUuid) {
            this.rankMin = rankMinUuid == null ? null : new LogicFilter<>(Rank.class, rankMinUuid, Op.AND);
            return this;
        }

        public Builder rankMax(Rank rankMax) {
            this.rankMax = rankMax == null ? null : new LogicFilter<>(rankMax, Op.AND);
            return this;
        }

        public Builder rankMax(UUID rankMaxUuid) {
            this.rankMax = rankMaxUuid == null ? null : new LogicFilter<>(Rank.class, rankMaxUuid, Op.AND);
            return this;
        }

        public Builder orClassification(Classification classification) {
            classifications.add(new LogicFilter<>(classification, Op.OR));
            return this;
        }

        public Builder orClassification(UUID uuid) {
            classifications.add(new LogicFilter<>(Classification.class, uuid, Op.OR));
            return this;
        }

        public Builder orClassifications(Collection<UUID> classificationUuids) {
            classificationUuids.forEach(u -> orClassification(u));
            return this;
        }

        public Builder notTaxon(Taxon taxon) {
            taxa.add(new LogicFilter<>(taxon, Op.NOT));
            return this;
        }

        public Builder includeUnpublished(boolean includeUnpublished) {
            this.includeUnpublished = includeUnpublished;
            return this;
        }

        public Builder includeRootNodes(boolean includeRootNodes) {
            this.includeRootNodes = includeRootNodes;
            return this;
        }

        public Builder sortMode(TaxonNodeFilterSortMode sortMode) {
            this.sortMode = sortMode;
            return this;
        }

        public Builder includeAbsentDistributions(boolean includeAbsentDistributions) {
            this.includeAbsentDistributions = includeAbsentDistributions;
            return this;
        }

        public Builder propagateDistributionToHigherTaxa(boolean propagateDistributionToHigherTaxa) {
            this.propagateDistributionToHigherTaxa = propagateDistributionToHigherTaxa;
            return this;
        }

        public Builder clearSubtrees() {
            subtrees.clear();
            return this;
        }

        public Builder clearAreas() {
            areaFilter.clear();
            return this;
        }

        public Builder clearTaxonNodes() {
            taxonNodes.clear();
            return this;
        }

        public Builder clearClassifications() {
            classifications.clear();
            return this;
        }

        public Builder clearTaxa() {
            taxa.clear();
            return this;
        }

        public Builder clearRanks() {
            rankMin = null;
            rankMax = null;
            return this;
        }

        public Builder clearDistributionStatus() {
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
}