/**
* Copyright (C) 2021 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.strategy.cache.occurrence;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;

import eu.etaxonomy.cdm.common.CdmUtils;
import eu.etaxonomy.cdm.model.common.CdmBase;
import eu.etaxonomy.cdm.model.common.Language;
import eu.etaxonomy.cdm.model.common.LanguageString;
import eu.etaxonomy.cdm.model.description.DescriptionElementBase;
import eu.etaxonomy.cdm.model.description.Feature;
import eu.etaxonomy.cdm.model.description.SpecimenDescription;
import eu.etaxonomy.cdm.model.description.TextData;
import eu.etaxonomy.cdm.model.occurrence.Collection;
import eu.etaxonomy.cdm.model.occurrence.DerivedUnit;
import eu.etaxonomy.cdm.model.occurrence.FieldUnit;
import eu.etaxonomy.cdm.model.occurrence.SpecimenOrObservationBase;
import eu.etaxonomy.cdm.strategy.StrategyBase;
import eu.etaxonomy.cdm.strategy.cache.common.IIdentifiableEntityCacheStrategy;

/**
 * @author a.mueller
 * @since 09.01.2021
 */
public abstract class OccurrenceCacheStrategyBase<T extends SpecimenOrObservationBase>
        extends StrategyBase
        implements IIdentifiableEntityCacheStrategy<T>{

    private static final long serialVersionUID = -6044178882022038807L;

    @Override
    public String getTitleCache(T specimen) {
        return getTitleCache(specimen, false);
    }

    /**
     * Returns the title cache for the given specimen.
     *
     * @param emptyIfBlank if <code>true</code> a blank result will be returned as empty string. Otherwise
     * the toString() result is returned.
     * @return the title cache
     */
    public String getTitleCache(T specimen, boolean emptyIfBlank) {
        if (specimen == null){
            return null;
        }
        specimen = CdmBase.deproxy(specimen);
        String result = doGetTitleCache(specimen);
        if (isBlank(result)){
            if (emptyIfBlank){
                result = "";
            }else{
                result = specimen.toString();
            }
        }
        return result;
    }

    public String getIdentityCache(T specimen){
        boolean emptyIfBlank = true;  //for future
        if (specimen == null){
            return null;
        }
        specimen = CdmBase.deproxy(specimen);  //for lazy loaded MediaSpecimen
        String result = doGetIdentityCache(specimen);
        if (isBlank(result)){
            return getTitleCache(specimen, emptyIfBlank);
        }
        return result;
    }

    protected abstract String doGetTitleCache(T occurrence);

    protected abstract String doGetIdentityCache(T occurrence);

    protected String getCollectionAndAccession(T occurrence){
        if (occurrence.isInstanceOf(FieldUnit.class)){
            return null;   //does not exist for field units
        }else{
            DerivedUnit specimen = CdmBase.deproxy(occurrence, DerivedUnit.class);
            String result = null;
            if (specimen.getCollection() != null){
                Collection collection = specimen.getCollection();
                if (isNotBlank(collection.getCode())){
                    result = collection.getCode();
                }
            }
            result = CdmUtils.concat(" ", result, CdmUtils.Ne(specimen.getMostSignificantIdentifier()));
            return result;
        }
    }

    protected String addPlantDescription(String result, String sep, SpecimenOrObservationBase<?> occurrence) {
        //plant description
        result = CdmUtils.concat(sep + " ", result, getPlantDescription(occurrence, null));
        return result;
    }

    private String getPlantDescription(SpecimenOrObservationBase<?> occurrence, Language language) {
        if (language == null) {
            language = Language.DEFAULT();
        }
        Feature feature = Feature.DESCRIPTION();
        LanguageString languageString = getTextDataAll(occurrence, feature).get(language);
        return (languageString == null ? null : languageString.getText());
    }

    protected Map<Language, LanguageString> getTextDataAll(SpecimenOrObservationBase<?> occurrence, Feature feature) {
        TextData result;
        try {
            result = getTextData(occurrence, feature, false);
        } catch (IllegalStateException e) {
            throw new IllegalStateException("Multiple text data for the same feature not yet supported", e);
        }
        if (result == null) {
            return new HashMap<>();
        }

        return result.getMultilanguageText();
    }

    private TextData getTextData(SpecimenOrObservationBase<?> occurrence,
            Feature feature, boolean isImageGallery) {
        if (feature == null) {
            return null;
        }
        TextData textData = null;

        Set<SpecimenDescription> descriptions;
        if (isImageGallery) {
            descriptions = occurrence.getSpecimenDescriptionImageGallery();
        } else {
            descriptions = occurrence.getSpecimenDescriptions(false);
        }
        // no description exists yet for this specimen
        if (descriptions.size() == 0) {
            return null;
        }
        // description already exists
        Set<DescriptionElementBase> existingTextData = new HashSet<>();
        for (SpecimenDescription description : descriptions) {
            // collect all existing text data
            for (DescriptionElementBase element : description.getElements()) {
                if (element.isInstanceOf(TextData.class)
                        && (feature.equals(element.getFeature()) || isImageGallery)) {
                    existingTextData.add(element);
                }
            }
        }
        // use existing text data if exactly one exists
        if (existingTextData.size() > 1) {
            throw new IllegalStateException(
                    "Specimen facade does not support more than one description text data of type "
                            + feature.getLabel());

        } else if (existingTextData.size() == 1) {
            return CdmBase.deproxy(existingTextData.iterator().next(),
                    TextData.class);
        } else {
            return textData;
        }
    }

    protected SortedSet<FieldUnit> getFieldUnits(DerivedUnit specimen) {
        SortedSet<FieldUnit> result = new TreeSet<>(getFieldUnitComparator());
        if (specimen.getOriginals() != null){
            for (SpecimenOrObservationBase<?> sob : specimen.getOriginals()){
                if (sob.isInstanceOf(FieldUnit.class)){
                    result.add(CdmBase.deproxy(sob, FieldUnit.class));
                }else{
                    result.addAll(getFieldUnits(CdmBase.deproxy(sob, DerivedUnit.class)));
                }
            }
        }
        return result;
    }

    //very preliminary comparator to guarantee a defined order
    private Comparator<FieldUnit> getFieldUnitComparator() {
        return new Comparator<FieldUnit>() {

            @Override
            public int compare(FieldUnit o1, FieldUnit o2) {
                return o1.getUuid().compareTo(o2.getUuid());
            }
        };
    }

}
