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
import java.util.List;
import java.util.Objects;
import java.util.Set;

import eu.etaxonomy.cdm.compare.taxon.TaxonNodeSortMode;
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
 * or {@link #clone()}.
 *
 * @author a.mueller
 * @see TaxonNodeFilterBuilder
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

    public static TaxonNodeFilterBuilder builder() {
        return new TaxonNodeFilterBuilder();
    }

    // ********************** copy / clone *****************************/

    /**
     * Returns a builder pre-filled with this filter's state.
     */
    public TaxonNodeFilterBuilder toBuilder() {
        return new TaxonNodeFilterBuilder(this);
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
}