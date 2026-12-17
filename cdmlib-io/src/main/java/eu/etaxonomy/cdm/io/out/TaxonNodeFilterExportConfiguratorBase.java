/**
* Copyright (C) 2023 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.out;

import java.io.File;
import java.util.UUID;
import java.util.function.UnaryOperator;

import eu.etaxonomy.cdm.filter.TaxonNodeFilter;
import eu.etaxonomy.cdm.filter.TaxonNodeFilterBuilder;
import eu.etaxonomy.cdm.filter.TaxonNodeFilter.TaxonNodeFilterSortMode;
import eu.etaxonomy.cdm.io.common.ExportConfiguratorBase;
import eu.etaxonomy.cdm.io.common.mapping.out.IExportTransformer;
import eu.etaxonomy.cdm.model.location.NamedArea;

/**
 * @author a.mueller
 * @date 20.07.2023
 */
public abstract class TaxonNodeFilterExportConfiguratorBase<STATE extends TaxonNodeFilterExportStateBase<CONFIG,STATE>, CONFIG extends TaxonNodeFilterExportConfiguratorBase<STATE, CONFIG>>
        extends ExportConfiguratorBase<STATE, IExportTransformer, File> {

    private static final long serialVersionUID = 1663876643435871032L;


    private TaxonNodeFilter taxonNodeFilter = TaxonNodeFilter.builder().build();

    private boolean doSynonyms = true;

    // ************************ CONSTRUCTOR ******************************/

    protected TaxonNodeFilterExportConfiguratorBase(IExportTransformer transformer) {
        super(transformer);
    }

    // ******************* TaxonNodeFilter ***********************************/

    public TaxonNodeFilter getTaxonNodeFilter() {
        return taxonNodeFilter;
    }

    public void resetTaxonNodeFilter() {
        this.taxonNodeFilter = TaxonNodeFilter.builder().build();
    }

    /**
     * Applies changes via {@link TaxonNodeFilter#toBuilder()} and stores the built filter.
     */
    private void updateTaxonNodeFilter(UnaryOperator<TaxonNodeFilterBuilder> updater) {
        this.taxonNodeFilter = updater.apply(this.taxonNodeFilter.toBuilder()).build();
    }

    public void setSortMode(TaxonNodeFilterSortMode sortMode) {
        updateTaxonNodeFilter(b -> b.sortMode(sortMode));
    }

    public void addAreaFilter(NamedArea area) {
        updateTaxonNodeFilter(b -> b.orArea(area));
    }

    public void setIncludeUnpublishedTaxa(boolean unpublished) {
        updateTaxonNodeFilter(b -> b.includeUnpublished(unpublished));
    }

    public void addClassificationFilter(UUID classificationUuid) {
        updateTaxonNodeFilter(b -> b.orClassification(classificationUuid));
    }

    public void addSubtreeFilter(UUID subtreeUuid) {
        updateTaxonNodeFilter(b -> b.orSubtree(subtreeUuid));
    }

    public void setIncludeAbsentDistributions(boolean includeAbsentDistributions) {
        updateTaxonNodeFilter(b -> b.includeAbsentDistributions(includeAbsentDistributions));
    }

    public void setPropagateDistributionToHigherTaxa(boolean propagateDistributionToHigherTaxa) {
        updateTaxonNodeFilter(b -> b.propagateDistributionToHigherTaxa(propagateDistributionToHigherTaxa));
    }

    public void setMaxRank(UUID maxRankUuid) {
        updateTaxonNodeFilter(b -> b.rankMax(maxRankUuid));
    }

    public boolean isDoSynonyms() {
        return doSynonyms;
    }
    public void setDoSynonyms(boolean doSynonyms) {
        this.doSynonyms = doSynonyms;
    }
}