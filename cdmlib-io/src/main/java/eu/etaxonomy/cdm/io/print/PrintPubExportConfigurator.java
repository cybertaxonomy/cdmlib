/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import eu.etaxonomy.cdm.database.ICdmDataSource;
import eu.etaxonomy.cdm.filter.TaxonNodeFilter.TaxonNodeFilterSortMode;
import eu.etaxonomy.cdm.io.common.ExportResultType;
import eu.etaxonomy.cdm.io.common.mapping.out.IExportTransformer;
import eu.etaxonomy.cdm.io.out.IFactExportConfigurator;
import eu.etaxonomy.cdm.io.out.TaxonNodeFilterExportConfiguratorBase;
import eu.etaxonomy.cdm.model.common.RelationshipBase.Direction;
import eu.etaxonomy.cdm.model.name.NameRelationshipType;

/**
 * Configuration class for the Print Publication export.
 *
 * Defines export options such as taxonomic scope, inclusion rules for facts,
 * synonyms, and identifiers, document structure features, and output
 * destination. This configurator is shared by the export engine and all
 * downstream mappers and builders.
 */
public class PrintPubExportConfigurator
        extends TaxonNodeFilterExportConfiguratorBase<PrintPubExportState, PrintPubExportConfigurator>
        implements IFactExportConfigurator {

    private static final long serialVersionUID = -5958099339227666207L;

    // General
    private String documentTitle = "Taxonomic Export";
    private boolean doFactualData = true;
    private boolean includeUnpublishedFacts = false;
    private TaxonNodeFilterSortMode defaultTaxonSortMode = TaxonNodeFilterSortMode.ALPHABETIC_WITH_RANK;

    // 1. Taxonomic Scope & Concepts
    private boolean includeMisappliedNames = true;
    private boolean includeProParteSynonyms = true;
    private boolean includeTaxonomicConceptReference = true; // "Secundum" for accepted taxa
    private boolean includeSynonymConceptReference = false; // "Secundum" for synonyms
    private boolean oneLinePerHomotypicGroup = true;
    /**
     * Name relationships appended after a printed name. Matching relations that
     * share the {@code non}/{@code nec} phrase are listed in one parenthesis
     * ({@code (non A nec B)}). Empty list disables the feature; defaults cover
     * later and treated-as-later homonyms.
     */
    private List<PrintPubNameRelationshipDisplay> nameRelationshipDisplays =
            PrintPubNameRelationshipDisplay.defaultHomonymDisplays();

    // 2. Type Information & Formatting
    /** Include {@code NameTypeDesignation}s (e.g. genus typified by a species name). */
    private boolean includeNameTypes = true;
    /** Include {@code SpecimenTypeDesignation}s. */
    private boolean includeSpecimenTypes = true;
    /** Include {@code TextualTypeDesignation}s (freetext type information). */
    private boolean includeFreetextTypeInformation = true;
    /**
     * When true (and {@link #oneLinePerHomotypicGroup} is true), specimen type
     * designations are appended to the homotypic-group paragraph with a space
     * instead of starting a new paragraph.
     */
    private boolean inlineSpecimenTypeInformation = false;
    /**
     * When true (and {@link #oneLinePerHomotypicGroup} is true), name type
     * designations are appended to the homotypic-group paragraph with a space
     * instead of starting a new paragraph.
     */
    private boolean inlineNameTypeInformation = false;
    /**
     * When true (and {@link #oneLinePerHomotypicGroup} is true), freetext type
     * designations are appended to the homotypic-group paragraph with a space
     * instead of starting a new paragraph.
     */
    private boolean inlineFreetextTypeInformation = false;

    // 3. Indices
    private boolean generateCommonNameIndex = false;
    private boolean generateScientificNameIndex = true;
    /** Include original spellings ({@code nameUsedInSource} / nomenclatural source) in the scientific name index. */
    private boolean includeOriginalSpellingsInIndex = false;
    /** Append a list of references used as sources for distribution data. */
    private boolean includeDistributionReferenceList = false;
    /** Append a list of references used as sources for common names. */
    private boolean includeCommonNameReferenceList = false;

    // 4. Appendix: Digital Identifiers
    private boolean appendIdentifierList = true;
    private boolean includeEmptyIds = true;
    private boolean includeWfoId = true;
    private boolean includeProtologueUris = true;
    private boolean includeIpniId = true;

    // 5. Appendix: Statistics
    private boolean includeStatisticsAppendix = false;
    /** When true, statistics are also broken down by taxonomic rank. */
    private boolean statisticsByRank = false;

    private boolean indentFacts;
    /** When true, type-designation paragraphs are indented (default). */
    private boolean indentTypeDesignations = true;

    // 5. Fact sorting
    private UUID featureTreeUuid;

    // 6. Monitoring
    private boolean monitorNameLabels = false;

    // 7. Output format
    private PrintPubOutputFormat outputFormat = PrintPubOutputFormat.ODT;

    public enum FeatureSortMode {
        FEATURE_TREE, ALPHABETICAL
    }

    public enum FactSortMode {
        PORTAL_LIKE, ALPHABETICAL
    }

    private FeatureSortMode featureSortMode = FeatureSortMode.FEATURE_TREE;
    private FactSortMode factSortMode = FactSortMode.PORTAL_LIKE;

    public static PrintPubExportConfigurator NewInstance(ICdmDataSource source) {
        PrintPubExportConfigurator result = new PrintPubExportConfigurator(null);
        result.setSource(source);
        return result;
    }

    public static PrintPubExportConfigurator NewInstance() {
        PrintPubExportConfigurator result = new PrintPubExportConfigurator(null);
        return result;
    }

    private PrintPubExportConfigurator(IExportTransformer transformer) {
        super(transformer);
        this.resultType = ExportResultType.BYTE_ARRAY;
        this.setTarget(TARGET.EXPORT_DATA);
        setUserFriendlyIOName("Print Publication Export");
        this.getTaxonNodeFilter().setSortMode(defaultTaxonSortMode);
    }

    @Override
    public PrintPubExportState getNewState() {
        return new PrintPubExportState(this);
    }

    @Override
    @SuppressWarnings("unchecked")
    protected void makeIoClassList() {
        ioClassList = new Class[] { PrintPubClassificationExport.class };
    }

    @Override
    public String getDestinationNameString() {
        if (this.getDestination() != null) {
            return this.getDestination().getName();
        }
        return null;
    }

    // --- Getters and Setters ---

    public String getDocumentTitle() {
        return documentTitle;
    }

    public void setDocumentTitle(String documentTitle) {
        this.documentTitle = documentTitle;
    }

    @Override
    public boolean isDoFactualData() {
        return doFactualData;
    }

    @Override
    public void setDoFactualData(boolean doFactualData) {
        this.doFactualData = doFactualData;
    }

    @Override
    public boolean isIncludeUnpublishedFacts() {
        return includeUnpublishedFacts;
    }

    @Override
    public void setIncludeUnpublishedFacts(boolean includeUnpublishedFacts) {
        this.includeUnpublishedFacts = includeUnpublishedFacts;
    }

    public boolean isIncludeMisappliedNames() {
        return includeMisappliedNames;
    }

    public void setIncludeMisappliedNames(boolean includeMisappliedNames) {
        this.includeMisappliedNames = includeMisappliedNames;
    }

    public boolean isIncludeProParteSynonyms() {
        return includeProParteSynonyms;
    }

    public void setIncludeProParteSynonyms(boolean includeProParteSynonyms) {
        this.includeProParteSynonyms = includeProParteSynonyms;
    }

    public boolean isIncludeTaxonomicConceptReference() {
        return includeTaxonomicConceptReference;
    }

    public void setIncludeTaxonomicConceptReference(boolean includeTaxonomicConceptReference) {
        this.includeTaxonomicConceptReference = includeTaxonomicConceptReference;
    }

    public boolean isIncludeSynonymConceptReference() {
        return includeSynonymConceptReference;
    }

    public void setIncludeSynonymConceptReference(boolean includeSynonymConceptReference) {
        this.includeSynonymConceptReference = includeSynonymConceptReference;
    }

    public boolean isIncludeNameTypes() {
        return includeNameTypes;
    }

    public void setIncludeNameTypes(boolean includeNameTypes) {
        this.includeNameTypes = includeNameTypes;
    }

    public boolean isIncludeSpecimenTypes() {
        return includeSpecimenTypes;
    }

    public void setIncludeSpecimenTypes(boolean includeSpecimenTypes) {
        this.includeSpecimenTypes = includeSpecimenTypes;
    }

    public boolean isIncludeFreetextTypeInformation() {
        return includeFreetextTypeInformation;
    }

    public void setIncludeFreetextTypeInformation(boolean includeFreetextTypeInformation) {
        this.includeFreetextTypeInformation = includeFreetextTypeInformation;
    }

    /** True when at least one type-designation kind is selected for export. */
    public boolean isIncludeAnyTypes() {
        return includeNameTypes || includeSpecimenTypes || includeFreetextTypeInformation;
    }

    public boolean isInlineSpecimenTypeInformation() {
        return inlineSpecimenTypeInformation;
    }

    public void setInlineSpecimenTypeInformation(boolean inlineSpecimenTypeInformation) {
        this.inlineSpecimenTypeInformation = inlineSpecimenTypeInformation;
    }

    public boolean isInlineNameTypeInformation() {
        return inlineNameTypeInformation;
    }

    public void setInlineNameTypeInformation(boolean inlineNameTypeInformation) {
        this.inlineNameTypeInformation = inlineNameTypeInformation;
    }

    public boolean isInlineFreetextTypeInformation() {
        return inlineFreetextTypeInformation;
    }

    public void setInlineFreetextTypeInformation(boolean inlineFreetextTypeInformation) {
        this.inlineFreetextTypeInformation = inlineFreetextTypeInformation;
    }

    /**
     * Convenience: true when every <em>included</em> type kind is rendered inline
     * on the homotypic-group line (ignored kinds do not count).
     */
    public boolean isInlineTypeInformation() {
        boolean anyIncluded = false;
        if (includeNameTypes) {
            anyIncluded = true;
            if (!inlineNameTypeInformation) {
                return false;
            }
        }
        if (includeSpecimenTypes) {
            anyIncluded = true;
            if (!inlineSpecimenTypeInformation) {
                return false;
            }
        }
        if (includeFreetextTypeInformation) {
            anyIncluded = true;
            if (!inlineFreetextTypeInformation) {
                return false;
            }
        }
        return anyIncluded;
    }

    /**
     * Sets or clears inline rendering for specimen, name and freetext types
     * together. Individual flags may still be changed afterwards.
     */
    public void setInlineTypeInformation(boolean inlineTypeInformation) {
        this.inlineSpecimenTypeInformation = inlineTypeInformation;
        this.inlineNameTypeInformation = inlineTypeInformation;
        this.inlineFreetextTypeInformation = inlineTypeInformation;
    }

    /**
     * True when at least one included type kind is rendered as its own paragraph
     * (i.e. not inlined on the homotypic-group line). Controls whether
     * type-designation indentation is meaningful.
     */
    public boolean hasSeparateTypeDesignationParagraphs() {
        if (!includeNameTypes && !includeSpecimenTypes && !includeFreetextTypeInformation) {
            return false;
        }
        if (!oneLinePerHomotypicGroup) {
            return true;
        }
        return includeNameTypes && !inlineNameTypeInformation
                || includeSpecimenTypes && !inlineSpecimenTypeInformation
                || includeFreetextTypeInformation && !inlineFreetextTypeInformation;
    }

    public boolean isGenerateCommonNameIndex() {
        return generateCommonNameIndex;
    }

    public void setGenerateCommonNameIndex(boolean generateCommonNameIndex) {
        this.generateCommonNameIndex = generateCommonNameIndex;
    }

    public boolean isGenerateScientificNameIndex() {
        return generateScientificNameIndex;
    }

    public void setGenerateScientificNameIndex(boolean generateScientificNameIndex) {
        this.generateScientificNameIndex = generateScientificNameIndex;
    }

    public boolean isIncludeOriginalSpellingsInIndex() {
        return includeOriginalSpellingsInIndex;
    }

    public void setIncludeOriginalSpellingsInIndex(boolean includeOriginalSpellingsInIndex) {
        this.includeOriginalSpellingsInIndex = includeOriginalSpellingsInIndex;
    }

    public boolean isIncludeDistributionReferenceList() {
        return includeDistributionReferenceList;
    }

    public void setIncludeDistributionReferenceList(boolean includeDistributionReferenceList) {
        this.includeDistributionReferenceList = includeDistributionReferenceList;
    }

    public boolean isIncludeCommonNameReferenceList() {
        return includeCommonNameReferenceList;
    }

    public void setIncludeCommonNameReferenceList(boolean includeCommonNameReferenceList) {
        this.includeCommonNameReferenceList = includeCommonNameReferenceList;
    }

    public boolean isAppendIdentifierList() {
        return appendIdentifierList;
    }

    public void setAppendIdentifierList(boolean appendIdentifierList) {
        this.appendIdentifierList = appendIdentifierList;
    }

    public boolean isIncludeEmptyIds() {
        return includeEmptyIds;
    }

    public void setIncludeEmptyIds(boolean includeEmptyIds) {
        this.includeEmptyIds = includeEmptyIds;
    }

    public boolean isIncludeWfoId() {
        return includeWfoId;
    }

    public void setIncludeWfoId(boolean includeWfoId) {
        this.includeWfoId = includeWfoId;
    }

    public boolean isIncludeProtologueUris() {
        return includeProtologueUris;
    }

    public void setIncludeProtologueUris(boolean includeProtologueUris) {
        this.includeProtologueUris = includeProtologueUris;
    }

    public boolean isIncludeIpniId() {
        return includeIpniId;
    }

    public void setIncludeIpniId(boolean includeIpniId) {
        this.includeIpniId = includeIpniId;
    }

    public boolean isIncludeStatisticsAppendix() {
        return includeStatisticsAppendix;
    }

    public void setIncludeStatisticsAppendix(boolean includeStatisticsAppendix) {
        this.includeStatisticsAppendix = includeStatisticsAppendix;
    }

    public boolean isStatisticsByRank() {
        return statisticsByRank;
    }

    public void setStatisticsByRank(boolean statisticsByRank) {
        this.statisticsByRank = statisticsByRank;
    }

    public UUID getFeatureTreeUuid() {
        return featureTreeUuid;
    }

    public void setFeatureTreeUuid(UUID featureTreeUuid) {
        this.featureTreeUuid = featureTreeUuid;
    }

    public FeatureSortMode getFeatureSortMode() {
        return featureSortMode;
    }

    public void setFeatureSortMode(FeatureSortMode featureSortMode) {
        this.featureSortMode = featureSortMode;
    }

    public FactSortMode getFactSortMode() {
        return factSortMode;
    }

    public void setFactSortMode(FactSortMode factSortMode) {
        this.factSortMode = factSortMode;
    }

    public boolean isOneLinePerHomotypicGroup() {
        return oneLinePerHomotypicGroup;
    }

    public void setOneLinePerHomotypicGroup(boolean oneLinePerHomotypicGroup) {
        this.oneLinePerHomotypicGroup = oneLinePerHomotypicGroup;
    }

    public List<PrintPubNameRelationshipDisplay> getNameRelationshipDisplays() {
        if (nameRelationshipDisplays == null) {
            nameRelationshipDisplays = new ArrayList<>();
        }
        return nameRelationshipDisplays;
    }

    public void setNameRelationshipDisplays(List<PrintPubNameRelationshipDisplay> nameRelationshipDisplays) {
        this.nameRelationshipDisplays = nameRelationshipDisplays == null
                ? new ArrayList<>()
                : new ArrayList<>(nameRelationshipDisplays);
    }

    /** Later homonym included in the shared {@code (non … nec …)} annotation (default on). */
    public boolean isDisplayLaterHomonym() {
        return hasNameRelationshipDisplay(NameRelationshipType.uuidLaterHomonym, Direction.relatedFrom);
    }

    public void setDisplayLaterHomonym(boolean displayLaterHomonym) {
        setNameRelationshipDisplayEnabled(NameRelationshipType.uuidLaterHomonym, Direction.relatedFrom,
                PrintPubNameRelationshipDisplay.DEFAULT_LABEL, displayLaterHomonym);
    }

    /**
     * Treated-as-later (shown as earlier) homonym included in the shared
     * {@code (non … nec …)} annotation (default on).
     */
    public boolean isDisplayTreatedAsLaterHomonym() {
        return hasNameRelationshipDisplay(NameRelationshipType.uuidTreatedAsLaterHomonym, Direction.relatedFrom);
    }

    public void setDisplayTreatedAsLaterHomonym(boolean displayTreatedAsLaterHomonym) {
        setNameRelationshipDisplayEnabled(NameRelationshipType.uuidTreatedAsLaterHomonym, Direction.relatedFrom,
                PrintPubNameRelationshipDisplay.DEFAULT_LABEL, displayTreatedAsLaterHomonym);
    }

    /**
     * Unspecific {@code non} relationship included in the shared
     * {@code (non … nec …)} annotation on the {@code relatedFrom} name (default on).
     */
    public boolean isDisplayUnspecificNon() {
        return hasNameRelationshipDisplay(NameRelationshipType.uuidNonUnspecific, Direction.relatedFrom);
    }

    public void setDisplayUnspecificNon(boolean displayUnspecificNon) {
        setNameRelationshipDisplayEnabled(NameRelationshipType.uuidNonUnspecific, Direction.relatedFrom,
                PrintPubNameRelationshipDisplay.DEFAULT_LABEL, displayUnspecificNon);
    }

    private boolean hasNameRelationshipDisplay(UUID typeUuid, Direction annotatedSide) {
        for (PrintPubNameRelationshipDisplay display : getNameRelationshipDisplays()) {
            if (display != null && typeUuid.equals(display.getRelationshipTypeUuid())
                    && annotatedSide == display.getAnnotatedSide()) {
                return true;
            }
        }
        return false;
    }

    private void setNameRelationshipDisplayEnabled(UUID typeUuid, Direction annotatedSide, String label,
            boolean enabled) {
        List<PrintPubNameRelationshipDisplay> displays = getNameRelationshipDisplays();
        displays.removeIf(display -> display != null && typeUuid.equals(display.getRelationshipTypeUuid())
                && annotatedSide == display.getAnnotatedSide());
        if (enabled) {
            displays.add(PrintPubNameRelationshipDisplay.of(typeUuid, annotatedSide, label));
        }
    }

    public boolean isMonitorNames() {
        return monitorNameLabels;
    }

    public void setMonitorNames(boolean monitorNameLabels) {
        this.monitorNameLabels = monitorNameLabels;
    }

    public boolean isIndentFacts() {
        return indentFacts;
    }

    public void setIndentFacts(boolean indentFacts) {
        this.indentFacts = indentFacts;
    }

    public boolean isIndentTypeDesignations() {
        return indentTypeDesignations;
    }

    public void setIndentTypeDesignations(boolean indentTypeDesignations) {
        this.indentTypeDesignations = indentTypeDesignations;
    }

    public PrintPubOutputFormat getOutputFormat() {
        return outputFormat == null ? PrintPubOutputFormat.ODT : outputFormat;
    }

    public void setOutputFormat(PrintPubOutputFormat outputFormat) {
        this.outputFormat = outputFormat == null ? PrintPubOutputFormat.ODT : outputFormat;
    }
}