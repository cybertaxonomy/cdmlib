/**
* Copyright (C) 2019 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.api.service.description;

import java.io.Serializable;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.UUID;

import eu.etaxonomy.cdm.common.monitor.IProgressMonitor;
import eu.etaxonomy.cdm.filter.TaxonNodeFilter;
import eu.etaxonomy.cdm.filter.TaxonNodeFilter.TaxonNodeFilterSortMode;
import eu.etaxonomy.cdm.model.reference.OriginalSourceType;

/**
 * Configuration base class for all {@link DescriptionAggregationBase description aggregations}.
 *
 * @author a.mueller
 * @since 03.11.2019
 */
public abstract class DescriptionAggregationConfigurationBase<TASK extends DescriptionAggregationBase>
            implements Serializable {

    private static final long serialVersionUID = -7914819539239986722L;

    private TaxonNodeFilter taxonNodeFilter;

    private AggregationSourceMode withinTaxonSourceMode = AggregationSourceMode.NONE; //to be defined by implementing class
    private AggregationSourceMode toParentSourceMode = AggregationSourceMode.NONE; //to be defined by implementing class

    private List<AggregationMode> aggregationModes;

    private boolean adaptBatchSize = true;

    private boolean doClearExistingDescription = false;

    private IProgressMonitor monitor;

    private EnumSet<OriginalSourceType> aggregatingSourceTypes = EnumSet.of(
            OriginalSourceType.PrimaryTaxonomicSource, OriginalSourceType.PrimaryMediaSource);

//******************* CONSTRUCTOR **********************/

    protected DescriptionAggregationConfigurationBase(TaxonNodeFilter filter,
            IProgressMonitor monitor, List<AggregationMode> aggregationModes) {
        this.taxonNodeFilter = filter;
        this.aggregationModes = aggregationModes;
        if(aggregationModes == null){
            aggregationModes = Arrays.asList(new AggregationMode[]{AggregationMode.WithinTaxon, AggregationMode.ToParent});
        }
        this.monitor = monitor;
    }

// ********************** METHODS ***************************/

    public abstract TASK getTaskInstance();

// ****************** GETTER / SETTER *****************/

    public List<AggregationMode> getAggregationModes() {
        return aggregationModes;
    }
    public void setAggregationMode(List<AggregationMode> aggregationModes) {
        this.aggregationModes = aggregationModes;
    }

    public IProgressMonitor getMonitor() {
        return monitor;
    }
    public void setMonitor(IProgressMonitor monitor) {
        this.monitor = monitor;
    }

    public TaxonNodeFilter getTaxonNodeFilter() {
        return taxonNodeFilter;
    }

    public boolean isDoClearExistingDescription() {
        return doClearExistingDescription;
    }

    public void setDoClearExistingDescription(boolean doClearExistingDescription) {
        this.doClearExistingDescription = doClearExistingDescription;
    }

    public EnumSet<OriginalSourceType> getAggregatingSourceTypes() {
        return aggregatingSourceTypes;
    }
    public void setAggregatingSourceTypes(EnumSet<OriginalSourceType> aggregatingSourceTypes) {
        this.aggregatingSourceTypes = aggregatingSourceTypes;
    }
    public void addAggregatingSourceTypes(OriginalSourceType sourceTypeToAdd){
        this.aggregatingSourceTypes.add(sourceTypeToAdd);
    }
    public boolean removeAggregatingSourceTypes(OriginalSourceType sourceTypeToRemove){
        return this.aggregatingSourceTypes.remove(sourceTypeToRemove);
    }

    public AggregationSourceMode getToParentSourceMode() {
        return toParentSourceMode;
    }
    public void setToParentSourceMode(AggregationSourceMode toParentSourceMode) {
        this.toParentSourceMode = toParentSourceMode;
    }
    public AggregationSourceMode getSourceMode(AggregationMode aggregationMode){
        AggregationSourceMode result;
        if (aggregationMode == AggregationMode.WithinTaxon){
            result = withinTaxonSourceMode;
        }else if (aggregationMode == AggregationMode.ToParent){
            result = toParentSourceMode;
        }else{
            throw new IllegalArgumentException("Aggregation mode not yet supported: " + aggregationMode);
        }
        return result == null ? AggregationSourceMode.NONE : result;
    }

    public AggregationSourceMode getWithinTaxonSourceMode() {
        return withinTaxonSourceMode;
    }
    public void setWithinTaxonSourceMode(AggregationSourceMode withinTaxonSourceMode) {
        this.withinTaxonSourceMode = withinTaxonSourceMode;
    }
    public boolean isAdaptBatchSize() {
        return adaptBatchSize;
    }
    public void setAdaptBatchSize(boolean adaptBatchSize) {
        this.adaptBatchSize = adaptBatchSize;
    }

    //************** TaxonNodeFilter methods **************

    public void resetTaxonNodeFilter() {
        this.taxonNodeFilter = TaxonNodeFilter.builder().build();
    }

    public void setSortMode(TaxonNodeFilterSortMode sortMode) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .sortMode(sortMode).build();
    }

    public void includeRootNodes(boolean includeRootNodes) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .includeRootNodes(includeRootNodes).build();
    }

    public void setIncludeUnpublishedFilter(boolean includeUnpublishedFilter) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .includeUnpublished(includeUnpublishedFilter).build();
    }

    public void addClassificationFilter(UUID classificationUuid) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .orClassification(classificationUuid).build();
    }

    public void addSubtreeFilter(UUID subtreeUuid) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .orSubtree(subtreeUuid).build();
    }

    public void addTaxonFilter(UUID taxonUuid) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .orTaxon(taxonUuid).build();
    }

    public void setRankMax(UUID rankMaxUuid) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .rankMax(rankMaxUuid).build();
    }

    public void setRankMin(UUID rankMinUuid) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .rankMin(rankMinUuid).build();
    }

    public void addAreaFilter(UUID areaUuid) {
        this.taxonNodeFilter = this.taxonNodeFilter.toBuilder()
                .orArea(areaUuid).build();
    }
}
