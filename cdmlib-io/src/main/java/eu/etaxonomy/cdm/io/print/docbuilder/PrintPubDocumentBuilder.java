/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print.docbuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import eu.etaxonomy.cdm.common.UTF8;
import eu.etaxonomy.cdm.io.print.PrintPubCitationRegistry;
import eu.etaxonomy.cdm.io.print.PrintPubExportState;
import eu.etaxonomy.cdm.io.print.compare.PrintPubFeatureKey;
import eu.etaxonomy.cdm.io.print.docmodel.IPrintPubDocumentElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubColumnSectionElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubLabeledTextElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubParagraphElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTableElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.PrintPubTextRole;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;
import eu.etaxonomy.cdm.io.print.dto.PrintPubConceptRelationDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubConceptRelationDTO.Kind;
import eu.etaxonomy.cdm.io.print.dto.PrintPubFactDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubNameDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubSynonymDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubSynonymGroupDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubTaxonSummaryDTO;
import eu.etaxonomy.cdm.io.print.util.PrintPubNonNestedHtmlTokenConverter;
import eu.etaxonomy.cdm.io.print.util.PrintPubNonNestedHtmlTokenizer;
import eu.etaxonomy.cdm.model.reference.Reference;
import eu.etaxonomy.cdm.strategy.cache.TagEnum;
import eu.etaxonomy.cdm.strategy.cache.TaggedText;

/**
 * Builds the Print/Publication document model.
 *
 * <p>
 * This builder does not write elements to the state's processor. Instead, it
 * returns a list containing the complete document model.
 * </p>
 *
 * <p>
 * Scientific-name index backlinks use occurrence anchors
 * ({@link #occurrenceAnchor(UUID, UUID, int)}) so that the same name can list
 * multiple page numbers — under several accepted taxa, and also multiple times
 * under one taxon (e.g. misapplied names with different sensu/sec).
 * </p>
 */
@Component("printPubDocumentBuilder")
public class PrintPubDocumentBuilder {

    private static final String SYNONYM_MARKER = UTF8.EQUALS_SIGN + " ";
    private static final String HOMOTYPIC_MARKER = UTF8.IDENTICAL_TO + " ";
    private static final String INVALID_NAME_MARKER = UTF8.MINUS + " ";
    private static final String ACC_SEC_MARKER = " sec. ";
    private static final String SYN_SEC_MARKER = " syn sec. ";

    private static final EnumSet<TagEnum> FULL_TITLE_CACHE_TAGS = EnumSet.allOf(TagEnum.class);
    private static final EnumSet<TagEnum> TITLE_CACHE_TAGS = TagEnum.titleCacheTags();

    public List<IPrintPubDocumentElement> buildLayout(PrintPubDocumentRequest request) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.addAll(buildHeader(request));
        elements.addAll(buildContent(request));

        if (request.hasBibliography()) {
            elements.addAll(buildBibliography(request.bibliography()));
        }

        if (request.hasDistributionReferences()) {
            elements.addAll(buildReferenceList(request.distributionReferences(),
                    "References for Distribution Data"));
        }

        if (request.hasCommonNameReferences()) {
            elements.addAll(buildReferenceList(request.commonNameReferences(),
                    "References for Common Names"));
        }

        if (request.includeScientificNameIndex()) {
            elements.addAll(buildScientificNameIndex(request));
        }

        if (request.includeCommonNameIndex()) {
            elements.addAll(buildCommonNameIndex(request.taxa()));
        }

        List<List<IPrintPubDocumentElement>> appendices = new ArrayList<>();
        if (request.includeIdentifierAppendix()) {
            List<IPrintPubDocumentElement> identifierAppendix = buildIdentifierAppendix(request);
            if (!identifierAppendix.isEmpty()) {
                appendices.add(identifierAppendix);
            }
        }
        if (request.includeStatisticsAppendix()) {
            List<IPrintPubDocumentElement> statisticsAppendix = buildStatisticsAppendix(request);
            if (!statisticsAppendix.isEmpty()) {
                appendices.add(statisticsAppendix);
            }
        }
        boolean numberAppendices = appendices.size() > 1;
        int appendixNumber = 1;
        for (List<IPrintPubDocumentElement> appendix : appendices) {
            elements.addAll(withAppendixNumber(appendix, numberAppendices ? appendixNumber++ : null));
        }

        return List.copyOf(elements);
    }

    protected List<IPrintPubDocumentElement> buildContent(PrintPubDocumentRequest request) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        if (request.taxa().isEmpty()) {
            return elements;
        }

        elements.add(new PrintPubSectionHeaderElement("Taxonomic Hierarchy", 1));

        PrintPubCitationRegistry citations = new PrintPubCitationRegistry();
        OccurrenceAnchorFactory anchors = new OccurrenceAnchorFactory();

        for (PrintPubTaxonSummaryDTO dto : request.taxa()) {
            if (dto != null) {
                elements.addAll(renderTaxon(request, citations, dto, anchors));
            }
        }

        return elements;
    }

    protected List<IPrintPubDocumentElement> buildCommonNameIndex(List<PrintPubTaxonSummaryDTO> taxa) {

        if (taxa == null || taxa.isEmpty()) {
            return List.of();
        }

        List<String> commonNames = taxa.stream().filter(Objects::nonNull).filter(dto -> dto.commonNames != null)
                .flatMap(dto -> dto.commonNames.stream()).filter(StringUtils::isNotBlank).map(String::trim).distinct()
                .sorted(String.CASE_INSENSITIVE_ORDER).toList();

        if (commonNames.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement("Index to Common Names", 1));

        for (String commonName : commonNames) {
            elements.add(new PrintPubParagraphElement(commonName));
        }

        return elements;
    }

    protected List<IPrintPubDocumentElement> buildHeader(PrintPubDocumentRequest request) {

        return List.of(new PrintPubSectionHeaderElement(request.documentTitle(), 1),
                new PrintPubParagraphElement("Total Taxa: " + request.taxa().size()), new PrintPubPageBreakElement());
    }

    private List<IPrintPubDocumentElement> renderTaxon(PrintPubDocumentRequest request,
            PrintPubCitationRegistry citations, PrintPubTaxonSummaryDTO taxonDto,
            OccurrenceAnchorFactory anchors) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(renderTaxonHeading(taxonDto, anchors));

        if (request.includeSynonyms()) {
            elements.addAll(renderSynonyms(request, citations, taxonDto, anchors));
        }

        elements.addAll(renderConceptRelations(request, taxonDto, anchors));

        elements.addAll(renderTaxonFacts(request, taxonDto));

        return elements;
    }

    private PrintPubTextRunElement renderTaxonHeading(PrintPubTaxonSummaryDTO taxonDto,
            OccurrenceAnchorFactory anchors) {

        List<Run> runs = new ArrayList<>();

        PrintPubNameDTO nameDto = taxonDto.nameDTO;

        if (nameDto != null) {

            UUID anchor = anchors.next(nameDto.uuid, taxonDto.uuid);
            if (anchor != null) {
                runs.add(new Run(RunType.REFERENCE_MARK, anchor));
            }

            runs.addAll(runsFromTaggedNameForTitle(nameDto.taggedNameList));
            runs.addAll(runsFromTaggedNameForTitle(nameDto.nameRelationshipAnnotations));
        }

        if (StringUtils.isNotBlank(taxonDto.secReferenceCitation)) {
            runs.add(new Run(RunType.TEXT, ACC_SEC_MARKER));
            runs.addAll(htmlRuns(taxonDto.secReferenceCitation));
        }

        return new PrintPubTextRunElement(null, runs, taxonNameRole(nameDto));
    }

    private PrintPubTextRunElement.PrintPubTextRole taxonNameRole(PrintPubNameDTO nameDto) {

        if (nameDto == null || nameDto.headingLevel == null) {
            return PrintPubTextRunElement.PrintPubTextRole.TAXON_NAME_LOWER;
        }

        return switch (nameDto.headingLevel) {
        case HIGHER -> PrintPubTextRunElement.PrintPubTextRole.TAXON_NAME_HIGHER;

        case INTERMEDIATE -> PrintPubTextRunElement.PrintPubTextRole.TAXON_NAME_INTERMEDIATE;

        case LOWER -> PrintPubTextRunElement.PrintPubTextRole.TAXON_NAME_LOWER;
        };
    }

    private List<IPrintPubDocumentElement> renderSynonyms(PrintPubDocumentRequest request,
            PrintPubCitationRegistry citations, PrintPubTaxonSummaryDTO taxonDto,
            OccurrenceAnchorFactory anchors) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();
        boolean oneLinePerHomotypicGroup = request.oneLinePerHomotypicGroup();

        // homotypic synonyms
        if (taxonDto.homotypicSynonymGroup != null) {
            PrintPubSynonymGroupDTO groupDto = taxonDto.homotypicSynonymGroup;
            boolean isHomotypicToAccepted = true;
            handleHomotypicGroup(request, groupDto, citations, elements, oneLinePerHomotypicGroup,
                    isHomotypicToAccepted, taxonDto.uuid, anchors);
        }

        // heterotypic synonyms
        for (PrintPubSynonymGroupDTO groupDto : taxonDto.heterotypicSynonymGroups) {
            boolean isHomotypicToAccepted = false;
            handleHomotypicGroup(request, groupDto, citations, elements, oneLinePerHomotypicGroup,
                    isHomotypicToAccepted, taxonDto.uuid, anchors);
        }

        return elements;
    }

    /**
     * Misapplied names and pro parte synonyms: one paragraph per relation,
     * using the pre-formatted {@link PrintPubConceptRelationDTO#taggedLabel}.
     */
    private List<IPrintPubDocumentElement> renderConceptRelations(PrintPubDocumentRequest request,
            PrintPubTaxonSummaryDTO taxonDto, OccurrenceAnchorFactory anchors) {

        if (taxonDto.conceptRelations == null || taxonDto.conceptRelations.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        for (PrintPubConceptRelationDTO relation : taxonDto.conceptRelations) {
            List<Run> runs = conceptRelationRuns(relation, taxonDto.uuid, anchors);
            if (!runs.isEmpty()) {
                elements.add(new PrintPubTextRunElement(null, runs, PrintPubTextRole.SYNONYM));
            }
        }

        return elements;
    }

    private List<Run> conceptRelationRuns(PrintPubConceptRelationDTO relation, UUID taxonUuid,
            OccurrenceAnchorFactory anchors) {

        List<Run> runs = new ArrayList<>();

        if (relation.nameDTO != null) {
            UUID anchor = anchors.next(relation.nameDTO.uuid, taxonUuid);
            if (anchor != null) {
                runs.add(new Run(RunType.REFERENCE_MARK, anchor));
            }
        }

        List<Run> labelRuns = runsFromTaggedName(relation.taggedLabel, FULL_TITLE_CACHE_TAGS);
        if (!labelRuns.isEmpty()) {
            runs.addAll(labelRuns);
        } else if (relation.nameDTO != null && StringUtils.isNotBlank(relation.nameDTO.scientificName)) {
            runs.add(new Run(RunType.TEXT, relation.nameDTO.scientificName.trim()));
        }

        return runs;
    }

    private void handleHomotypicGroup(PrintPubDocumentRequest request, PrintPubSynonymGroupDTO groupDto,
            PrintPubCitationRegistry citations, List<IPrintPubDocumentElement> elements,
            boolean oneLinePerHomotypicGroup, boolean isHomotypicToAccepted, UUID taxonUuid,
            OccurrenceAnchorFactory anchors) {

        // firstInGroup → "=" vs "≡" marker; firstInParagraph → leading LINE_BREAK.
        // Homotypic synonyms of the accepted name start with firstInGroup=false (≡)
        // but must not get a leading LINE_BREAK (that created a blank line after the taxon).
        boolean firstInGroup = !isHomotypicToAccepted;
        boolean firstInParagraph = true;
        List<Run> runs = new ArrayList<>();
        List<IPrintPubDocumentElement> additionalElements = new ArrayList<>();
        for (PrintPubSynonymDTO synonym : groupDto.synonyms) {

            SynonymModel model = renderSingleSynonym(request, citations, firstInGroup, firstInParagraph,
                    synonym, oneLinePerHomotypicGroup, taxonUuid, anchors);

            runs.addAll(model.runs());
            additionalElements.addAll(model.additionalElements());
            firstInGroup = false;
            firstInParagraph = false;
        }

        boolean inlineTypes = request.oneLinePerHomotypicGroup();
        appendTypeInformation(request, groupDto.specimenTypeString,
                inlineTypes && request.inlineSpecimenTypeInformation(), runs, additionalElements);
        appendTypeInformation(request, groupDto.nameTypeString,
                inlineTypes && request.inlineNameTypeInformation(), runs, additionalElements);
        appendTypeInformation(request, groupDto.freetextTypeString,
                inlineTypes && request.inlineFreetextTypeInformation(), runs, additionalElements);

        if (!runs.isEmpty()) {
            elements.add(new PrintPubTextRunElement(null, runs, PrintPubTextRole.SYNONYM));
        }

        elements.addAll(additionalElements);
    }

    /**
     * Appends type designation text either inline (leading space on the synonym
     * runs) or as a separate type-designation paragraph.
     */
    private void appendTypeInformation(PrintPubDocumentRequest request, String typeString, boolean inline,
            List<Run> synonymRuns, List<IPrintPubDocumentElement> additionalElements) {

        if (StringUtils.isBlank(typeString)) {
            return;
        }

        List<Run> typeRuns = PrintPubNonNestedHtmlTokenConverter
                .toRuns(PrintPubNonNestedHtmlTokenizer.tokenize(typeString.trim()));
        if (typeRuns.isEmpty()) {
            return;
        }

        if (inline && !synonymRuns.isEmpty()) {
            synonymRuns.add(new Run(RunType.TEXT, " "));
            synonymRuns.addAll(typeRuns);
            return;
        }

        additionalElements.add(new PrintPubTextRunElement(null, typeRuns, typeDesignationRole(request)));
    }

    /**
     * Indented type paragraphs use a flat left indent at synonym wrap depth
     * ({@link PrintPubTextRole#TYPE_DESIGNATION_INDENT}).
     */
    private PrintPubTextRole typeDesignationRole(PrintPubDocumentRequest request) {
        return request.indentTypeDesignations()
                ? PrintPubTextRole.TYPE_DESIGNATION_INDENT
                : PrintPubTextRole.TYPE_DESIGNATION;
    }

    /**
     * Returns both the synonym runs and any separate model elements belonging to
     * the synonym, such as type-specimen paragraphs.
     */
    private SynonymModel renderSingleSynonym(PrintPubDocumentRequest request, PrintPubCitationRegistry citations,
            boolean firstInGroup, boolean firstInParagraph, PrintPubSynonymDTO synonym,
            boolean oneLinePerHomotypicGroup, UUID taxonUuid, OccurrenceAnchorFactory anchors) {
        String prefix;

        if (synonym.isInvalidDesignation) {
            prefix = INVALID_NAME_MARKER;
        } else if (firstInGroup) {
            prefix = SYNONYM_MARKER;
        } else {
            prefix = HOMOTYPIC_MARKER;
        }

        // Separate subsequent synonyms: new line (multi-line mode) or a space (one-line mode).
        boolean newLine = !firstInParagraph && !oneLinePerHomotypicGroup;
        boolean leadingSpace = !firstInParagraph && oneLinePerHomotypicGroup;

        List<Run> runs = synonymRuns(synonym, prefix, newLine, leadingSpace, taxonUuid, anchors);

        if (request.includeSynonymConceptReferences() && StringUtils.isNotBlank(synonym.secReference)) {
            String citationSuffix = citations.incrementShortCitation(synonym.secReference);
            runs.add(new Run(RunType.TEXT, SYN_SEC_MARKER));
            runs.addAll(htmlRuns(synonym.secReference));
            if (StringUtils.isNotEmpty(citationSuffix)) {
                runs.add(new Run(RunType.TEXT, citationSuffix));
            }
        }

        List<IPrintPubDocumentElement> additionalElements = new ArrayList<>();

        return new SynonymModel(runs, additionalElements);
    }

    private List<IPrintPubDocumentElement> renderTaxonFacts(PrintPubDocumentRequest request,
            PrintPubTaxonSummaryDTO dto) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        if (StringUtils.isNotBlank(dto.distributionString)) {
            elements.add(new PrintPubLabeledTextElement("Distribution", dto.distributionString));
        }

        if (StringUtils.isNotBlank(dto.commonNameString)) {
            elements.add(new PrintPubLabeledTextElement("Common Names", dto.commonNameString));
        }

        if (dto.facts == null || dto.facts.isEmpty()) {
            return elements;
        }

        Map<PrintPubFeatureKey, List<PrintPubFactDTO>> groups = dto.facts.stream().filter(Objects::nonNull)
                .collect(Collectors.groupingBy(fact -> new PrintPubFeatureKey(fact.featureUuid, fact.label),
                        LinkedHashMap::new, Collectors.toList()));

        for (Map.Entry<PrintPubFeatureKey, List<PrintPubFactDTO>> entry : groups.entrySet()) {

            PrintPubFeatureKey key = entry.getKey();
            List<PrintPubFactDTO> facts = entry.getValue();

            List<Run> combinedRuns = buildFactRuns(facts);

            if (combinedRuns.isEmpty()) {
                continue;
            }

            String label = StringUtils.defaultIfBlank(key.getLabel(), "Facts");

            elements.add(new PrintPubTextRunElement(label, combinedRuns,
                    request.indentFacts() ? PrintPubTextRole.FACT_GROUP_INDENT : PrintPubTextRole.FACT_GROUP));
        }

        return elements;
    }

    private List<Run> buildFactRuns(List<PrintPubFactDTO> facts) {

        List<Run> runs = new ArrayList<>();
        boolean first = true;

        for (PrintPubFactDTO fact : facts) {
            if (fact == null) {
                continue;
            }

            List<Run> factRuns = PrintPubNonNestedHtmlTokenConverter
                    .toRuns(PrintPubNonNestedHtmlTokenizer.tokenize(fact.text));

            boolean hasCitations = fact.citations != null && !fact.citations.isEmpty();

            if (factRuns.isEmpty() && !hasCitations) {
                continue;
            }

            if (!first) {
                runs.add(new Run(RunType.TEXT, " "));
            }

            first = false;
            runs.addAll(factRuns);

            if (hasCitations) {
                runs.add(new Run(RunType.TEXT, " ["));
                boolean firstCitation = true;
                for (String citation : fact.citations) {
                    if (StringUtils.isBlank(citation)) {
                        continue;
                    }
                    if (!firstCitation) {
                        runs.add(new Run(RunType.TEXT, "; "));
                    }
                    firstCitation = false;
                    runs.addAll(htmlRuns(citation));
                }
                runs.add(new Run(RunType.TEXT, "]"));
            }
        }

        return runs;
    }

    protected List<IPrintPubDocumentElement> buildBibliography(List<Reference> bibliography) {
        return buildReferenceList(bibliography, "Bibliography");
    }

    /**
     * Bibliography-style section with the given title (full references, sorted by caller).
     */
    protected List<IPrintPubDocumentElement> buildReferenceList(List<Reference> references, String sectionTitle) {

        if (references == null || references.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement(
                StringUtils.isBlank(sectionTitle) ? "Bibliography" : sectionTitle, 1));

        for (Reference reference : references) {
            if (reference == null) {
                continue;
            }

            String title = reference.getTitleCache();

            if (StringUtils.isBlank(title)) {
                continue;
            }

            List<Run> runs = PrintPubNonNestedHtmlTokenConverter.toRuns(PrintPubNonNestedHtmlTokenizer.tokenize(title));

            if (!runs.isEmpty()) {
                elements.add(
                        new PrintPubTextRunElement(null, runs, PrintPubTextRunElement.PrintPubTextRole.BIBLIOGRAPHY));
            }
        }

        return elements;
    }

    protected List<IPrintPubDocumentElement> buildScientificNameIndex(PrintPubDocumentRequest request) {

        List<NameIndexEntry> entries = collectScientificNameIndexEntries(request);

        if (entries.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement("Index to Scientific Names", 1));

        List<IPrintPubDocumentElement> indexEntries = new ArrayList<>();
        for (NameIndexEntry entry : entries) {
            List<Run> nameRuns = runsFromTaggedName(
                    withoutNameInSource(entry.taggedNameList), TITLE_CACHE_TAGS);
            if (nameRuns.isEmpty() && StringUtils.isNotBlank(entry.scientificName)) {
                nameRuns.add(new Run(RunType.ITALIC, entry.scientificName.trim()));
            }
            if (!entry.occurrenceAnchors.isEmpty()) {
                nameRuns.add(new Run(RunType.DOT_LEADER));
                boolean firstPage = true;
                for (UUID anchor : entry.occurrenceAnchors) {
                    if (!firstPage) {
                        nameRuns.add(new Run(RunType.TEXT, ", "));
                    }
                    firstPage = false;
                    nameRuns.add(new Run(RunType.PAGE_REFERENCE, anchor));
                }
            }
            indexEntries.add(new PrintPubTextRunElement(null, nameRuns, PrintPubTextRole.SCIENTIFIC_NAME_INDEX));
        }
        elements.add(new PrintPubColumnSectionElement(2, indexEntries));

        return elements;
    }

    /**
     * Aggregates names by identity (name UUID, else scientific name) and collects
     * occurrence anchors in the same order as body {@link RunType#REFERENCE_MARK}s
     * so multiple MAN / pro parte rows (also under one taxon) get distinct page refs.
     */
    private List<NameIndexEntry> collectScientificNameIndexEntries(PrintPubDocumentRequest request) {

        Map<String, NameIndexEntry> byKey = new LinkedHashMap<>();
        OccurrenceAnchorFactory anchors = new OccurrenceAnchorFactory();

        for (PrintPubTaxonSummaryDTO taxon : request.taxa()) {
            if (taxon == null) {
                continue;
            }
            // Must mirror renderTaxon: accepted → (optional) synonyms → concept relations
            registerNameOccurrence(byKey, taxon.nameDTO, taxon.uuid, anchors,
                    request.includeOriginalSpellingsInIndex());
            if (request.includeSynonyms()) {
                for (PrintPubNameDTO synonymName : synonymScientificNameDtos(taxon).toList()) {
                    registerNameOccurrence(byKey, synonymName, taxon.uuid, anchors,
                            request.includeOriginalSpellingsInIndex());
                }
            }
            for (PrintPubNameDTO relationName : conceptRelationScientificNameDtos(taxon).toList()) {
                registerNameOccurrence(byKey, relationName, taxon.uuid, anchors,
                        request.includeOriginalSpellingsInIndex());
            }
        }

        return byKey.values().stream()
                .sorted((e1, e2) -> String.CASE_INSENSITIVE_ORDER.compare(
                        e1.scientificName == null ? "" : e1.scientificName,
                        e2.scientificName == null ? "" : e2.scientificName))
                .toList();
    }

    private void registerNameOccurrence(Map<String, NameIndexEntry> byKey, PrintPubNameDTO nameDto, UUID taxonUuid,
            OccurrenceAnchorFactory anchors, boolean includeOriginalSpellings) {

        if (nameDto == null) {
            return;
        }

        UUID anchor = anchors.next(nameDto.uuid, taxonUuid);
        mergeNameIndexEntry(byKey, nameDto, anchor);

        if (includeOriginalSpellings && nameDto.originalSpellings != null) {
            for (PrintPubNameDTO original : nameDto.originalSpellings) {
                if (original != null) {
                    // Original spelling shares the corrected name's page occurrence(s)
                    mergeNameIndexEntry(byKey, original, anchor);
                }
            }
        }
    }

    private void mergeNameIndexEntry(Map<String, NameIndexEntry> byKey, PrintPubNameDTO nameDto, UUID anchor) {

        String key = nameIndexKey(nameDto);
        if (key == null) {
            return;
        }

        NameIndexEntry entry = byKey.computeIfAbsent(key, k -> new NameIndexEntry(nameDto));
        entry.mergeDisplay(nameDto);
        if (anchor != null) {
            entry.occurrenceAnchors.add(anchor);
        }
    }

    private static String nameIndexKey(PrintPubNameDTO nameDto) {

        if (nameDto == null) {
            return null;
        }
        if (nameDto.uuid != null) {
            return "uuid:" + nameDto.uuid;
        }
        if (StringUtils.isNotBlank(nameDto.scientificName)) {
            return "name:" + nameDto.scientificName.trim().toLowerCase();
        }
        return null;
    }

    /**
     * Deterministic anchor for one name occurrence (name + accepted taxon +
     * sequence). Sequence distinguishes multiple rows of the same name under the
     * same taxon (e.g. MAN with different sensu/sec).
     */
    static UUID occurrenceAnchor(UUID nameUuid, UUID taxonUuid, int occurrenceIndex) {

        if (nameUuid == null) {
            return null;
        }
        String basis = nameUuid + "@" + (taxonUuid == null ? "" : taxonUuid) + "#" + occurrenceIndex;
        return UUID.nameUUIDFromBytes(basis.getBytes(StandardCharsets.UTF_8));
    }

    private Stream<PrintPubNameDTO> scientificNameDtosSorted(List<PrintPubTaxonSummaryDTO> taxonDtos) {

        if (taxonDtos == null) {
            return Stream.empty();
        }

        return taxonDtos.stream().filter(Objects::nonNull)
                .flatMap(taxon -> Stream.concat(
                        Stream.concat(Stream.ofNullable(taxon.nameDTO), synonymScientificNameDtos(taxon)),
                        conceptRelationScientificNameDtos(taxon)))
                .distinct()
                .sorted((n1, n2) -> String.CASE_INSENSITIVE_ORDER.compare(
                        n1.scientificName == null ? "" : n1.scientificName,
                        n2.scientificName == null ? "" : n2.scientificName));
    }

    private Stream<PrintPubNameDTO> synonymScientificNameDtos(PrintPubTaxonSummaryDTO taxon) {

        if (taxon.heterotypicSynonymGroups == null && taxon.homotypicSynonymGroup == null) {
            return Stream.empty();
        }

        Set<PrintPubSynonymGroupDTO> groupSet = new HashSet<>();
        if (taxon.heterotypicSynonymGroups != null) {
            groupSet.addAll(taxon.heterotypicSynonymGroups);
        }
        if (taxon.homotypicSynonymGroup != null) {
            groupSet.add(taxon.homotypicSynonymGroup);
        }

        return groupSet.stream().filter(group -> group.synonyms != null).flatMap(group -> group.synonyms.stream())
                .map(synonym -> synonym.nameDTO);
    }

    private Stream<PrintPubNameDTO> conceptRelationScientificNameDtos(PrintPubTaxonSummaryDTO taxon) {

        if (taxon.conceptRelations == null) {
            return Stream.empty();
        }

        return taxon.conceptRelations.stream()
                .map(relation -> relation.nameDTO)
                .filter(Objects::nonNull)
                .filter(name -> name.uuid != null || StringUtils.isNotBlank(name.scientificName));
    }

    protected List<IPrintPubDocumentElement> buildCommonNameIndex(PrintPubExportState state) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement("Index to Common Names", 1));

        state.getTaxa().stream().filter(Objects::nonNull).filter(dto -> dto.commonNames != null)
                .flatMap(dto -> dto.commonNames.stream()).filter(StringUtils::isNotBlank).map(String::trim)
                .sorted(String.CASE_INSENSITIVE_ORDER)
                .forEach(commonName -> elements.add(new PrintPubParagraphElement(commonName)));

        return elements;
    }

    protected List<IPrintPubDocumentElement> buildIdentifierAppendix(PrintPubDocumentRequest request) {

        List<PrintPubTaxonSummaryDTO> taxonDtos = request.taxa();

        if (!request.includeIdentifierAppendix() || taxonDtos.isEmpty()) {
            return List.of();
        }

        List<PrintPubNameDTO> names = scientificNameDtosSorted(taxonDtos).toList();
        if (names.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> rows = new ArrayList<>();
        for (PrintPubNameDTO nameDto : names) {

            if (!request.includeEmptyIds() && !hasAnySelectedIdentifier(nameDto, request)) {
                continue;
            }

            List<Run> runs = new ArrayList<>();
            List<Run> nameRuns = runsFromTaggedName(
                    withoutNameInSource(nameDto.taggedNameList), TITLE_CACHE_TAGS);

            if (!nameRuns.isEmpty()) {
                runs.addAll(nameRuns);
            } else if (StringUtils.isNotBlank(nameDto.scientificName)) {
                runs.add(new Run(RunType.TEXT, nameDto.scientificName.trim()));
            }

            StringBuilder suffix = new StringBuilder();

            if (request.includeWfoId()) {
                appendAppendixField(suffix, "WFO", nameDto.wfoIds);
            }

            if (request.includeIpniId()) {
                appendAppendixField(suffix, "IPNI", nameDto.ipniIds);
            }

            if (request.includeProtologueUris()) {
                appendAppendixField(suffix, "URL", nameDto.links);
            }

            if (suffix.length() > 0) {
                runs.add(new Run(RunType.TEXT, "; " + suffix));
            }

            if (!runs.isEmpty()) {
                rows.add(new PrintPubTextRunElement(runs));
            }
        }

        if (rows.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement(appendixTitle("Digital Identifiers"), 1));
        elements.addAll(rows);

        return elements;
    }

    /**
     * Optional statistics appendix: accepted taxa, synonyms, misapplications,
     * pro parte synonyms and original spellings (the latter three only when
     * count &gt; 0). Optionally broken down by rank as a table (ranks as rows,
     * entity kinds as columns, plus a total row).
     */
    protected List<IPrintPubDocumentElement> buildStatisticsAppendix(PrintPubDocumentRequest request) {

        StatisticsTotals totals = collectStatistics(request.taxa());

        List<IPrintPubDocumentElement> elements = new ArrayList<>();
        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement(appendixTitle("Statistics"), 1));

        if (request.statisticsByRank()) {
            elements.add(buildStatisticsByRankTable(totals));
        } else {
            elements.addAll(statisticLines(totals));
        }

        return elements;
    }

    private PrintPubTableElement buildStatisticsByRankTable(StatisticsTotals totals) {

        List<StatColumn> columns = statisticColumns(totals);
        List<String> columnHeaders = columns.stream().map(StatColumn::header).toList();

        List<String> rowLabels = new ArrayList<>();
        List<List<String>> data = new ArrayList<>();

        for (Map.Entry<RankKey, StatisticsTotals> entry : totals.byRank.entrySet()) {
            rowLabels.add(entry.getKey().label());
            data.add(statisticValues(entry.getValue(), columns));
        }

        rowLabels.add("Total");
        data.add(statisticValues(totals, columns));

        return new PrintPubTableElement("Rank", columnHeaders, rowLabels, data);
    }

    private List<IPrintPubDocumentElement> statisticLines(StatisticsTotals totals) {

        List<IPrintPubDocumentElement> lines = new ArrayList<>();
        for (StatColumn column : statisticColumns(totals)) {
            lines.add(new PrintPubParagraphElement(column.header() + ": " + column.value(totals)));
        }
        return lines;
    }

    private List<StatColumn> statisticColumns(StatisticsTotals totals) {

        List<StatColumn> columns = new ArrayList<>();
        columns.add(StatColumn.ACCEPTED);
        columns.add(StatColumn.SYNONYMS);
        if (totals.proParte > 0) {
            columns.add(StatColumn.PRO_PARTE);
        }
        if (totals.misapplied > 0) {
            columns.add(StatColumn.MISAPPLICATIONS);
        }
        if (totals.originalSpellings > 0) {
            columns.add(StatColumn.ORIGINAL_SPELLINGS);
        }
        return columns;
    }

    private List<String> statisticValues(StatisticsTotals totals, List<StatColumn> columns) {
        return columns.stream().map(column -> Integer.toString(column.value(totals))).toList();
    }

    private StatisticsTotals collectStatistics(List<PrintPubTaxonSummaryDTO> taxa) {

        StatisticsTotals totals = new StatisticsTotals();
        if (taxa == null) {
            return totals;
        }

        for (PrintPubTaxonSummaryDTO taxon : taxa) {
            if (taxon == null) {
                continue;
            }

            totals.accepted++;
            incrementRank(totals, taxon.nameDTO, StatKind.ACCEPTED);

            for (PrintPubNameDTO synonymName : synonymScientificNameDtos(taxon).toList()) {
                totals.synonyms++;
                incrementRank(totals, synonymName, StatKind.SYNONYM);
                countOriginalSpellings(totals, synonymName);
            }

            if (taxon.conceptRelations != null) {
                for (PrintPubConceptRelationDTO relation : taxon.conceptRelations) {
                    if (relation == null) {
                        continue;
                    }
                    if (relation.kind == Kind.PRO_PARTE) {
                        totals.proParte++;
                        incrementRank(totals, relation.nameDTO, StatKind.PRO_PARTE);
                    } else {
                        // default / MISAPPLIED
                        totals.misapplied++;
                        incrementRank(totals, relation.nameDTO, StatKind.MISAPPLIED);
                    }
                    if (relation.nameDTO != null) {
                        countOriginalSpellings(totals, relation.nameDTO);
                    }
                }
            }

            countOriginalSpellings(totals, taxon.nameDTO);
        }

        return totals;
    }

    private void countOriginalSpellings(StatisticsTotals totals, PrintPubNameDTO nameDto) {

        if (nameDto == null || nameDto.originalSpellings == null) {
            return;
        }
        for (PrintPubNameDTO original : nameDto.originalSpellings) {
            if (original == null) {
                continue;
            }
            totals.originalSpellings++;
            incrementRank(totals, original, StatKind.ORIGINAL_SPELLING);
        }
    }

    private void incrementRank(StatisticsTotals totals, PrintPubNameDTO nameDto, StatKind kind) {

        RankKey key = RankKey.from(nameDto);
        StatisticsTotals rankTotals = totals.byRank.computeIfAbsent(key, k -> new StatisticsTotals());
        switch (kind) {
        case ACCEPTED -> rankTotals.accepted++;
        case SYNONYM -> rankTotals.synonyms++;
        case MISAPPLIED -> rankTotals.misapplied++;
        case PRO_PARTE -> rankTotals.proParte++;
        case ORIGINAL_SPELLING -> rankTotals.originalSpellings++;
        }
    }

    private boolean hasAnySelectedIdentifier(PrintPubNameDTO nameDto, PrintPubDocumentRequest request) {

        if (nameDto == null) {
            return false;
        }

        return request.includeWfoId() && hasValues(nameDto.wfoIds)
                || request.includeIpniId() && hasValues(nameDto.ipniIds)
                || request.includeProtologueUris() && hasValues(nameDto.links);
    }

    /**
     * Drops the original-spelling suffix embedded in {@code getTaggedFullTitle()}
     * ({@code [as "…"]}). {@link #TITLE_CACHE_TAGS} already excludes
     * {@link TagEnum#nameInSourceSeparator}, but keeps the enclosed {@code name}/{@code rank}
     * tags — truncating at the first separator avoids bare epithets in index/appendix labels.
     * Separate original-spelling index rows use {@code originalSpellings} instead.
     */
    private static List<TaggedText> withoutNameInSource(List<TaggedText> taggedName) {
        if (taggedName == null || taggedName.isEmpty()) {
            return List.of();
        }
        List<TaggedText> truncated = new ArrayList<>(taggedName.size());
        for (TaggedText taggedText : taggedName) {
            if (taggedText.getType() == TagEnum.nameInSourceSeparator) {
                break;
            }
            truncated.add(taggedText);
        }
        return truncated;
    }

    private List<Run> runsFromTaggedName(List<TaggedText> taggedName, EnumSet<TagEnum> supportedTags) {

        List<Run> runs = new ArrayList<>();

        if (taggedName == null) {
            return runs;
        }

        // Same spacing rules as TaggedTextFormatter.createString(): insert a single
        // whitespace only between two non-separator tags. Separators (incl. quotes,
        // ", non ", whitespace before auct.) already carry the needed spaces.
        boolean wasSeparator = true;
        for (TaggedText taggedText : taggedName) {

            if (!supportedTags.contains(taggedText.getType())) {
                continue;
            }
            String text = taggedText.getText();

            if (StringUtils.isEmpty(text)) {
                continue;
            }

            boolean isSeparator = taggedText.getType().isSeparator();
            if (!wasSeparator && !isSeparator) {
                runs.add(new Run(RunType.TEXT, " "));
            }

            if (taggedText.getType() == TagEnum.name) {
                runs.add(new Run(RunType.ITALIC, text));
            } else {
                // Secundum / other reference text may contain HTML (<i>, <b>, …).
                runs.addAll(htmlRuns(text));
            }
            wasSeparator = isSeparator;
        }

        return runs;
    }

    private List<Run> runsFromTaggedNameForTitle(List<TaggedText> taggedName) {

        List<Run> runs = new ArrayList<>();

        if (taggedName == null) {
            return runs;
        }

        boolean wasSeparator = true;
        for (TaggedText taggedText : taggedName) {
            String text = taggedText.getText();

            if (StringUtils.isEmpty(text)) {
                continue;
            }

            boolean isSeparator = taggedText.getType().isSeparator();
            if (!wasSeparator && !isSeparator) {
                runs.add(new Run(RunType.TEXT, " "));
            }

            RunType type = taggedText.getType() == TagEnum.name ? RunType.BOLD_ITALIC : RunType.BOLD;

            runs.add(new Run(type, text));
            wasSeparator = isSeparator;
        }

        return runs;
    }

    private List<Run> synonymRuns(PrintPubSynonymDTO synonym, String prefix, boolean newLine,
            boolean leadingSpace, UUID taxonUuid, OccurrenceAnchorFactory anchors) {

        List<Run> runs = new ArrayList<>();

        if (newLine) {
            runs.add(new Run(RunType.LINE_BREAK, ""));
        } else if (leadingSpace) {
            runs.add(new Run(RunType.TEXT, " "));
        }

        runs.add(new Run(RunType.TEXT, prefix));

        UUID anchor = anchors.next(synonym.nameDTO != null ? synonym.nameDTO.uuid : null, taxonUuid);
        if (anchor != null) {
            runs.add(new Run(RunType.REFERENCE_MARK, anchor));
        }
        List<Run> nameRuns = runsFromTaggedName(
                synonym.nameDTO != null ? synonym.nameDTO.taggedNameList : null, FULL_TITLE_CACHE_TAGS);

        if (!nameRuns.isEmpty()) {
            runs.addAll(nameRuns);
        } else if (StringUtils.isNotBlank(synonym.titleCache)) {
            runs.addAll(htmlRuns(synonym.titleCache.trim()));
        }

        if (synonym.nameDTO != null) {
            runs.addAll(runsFromTaggedName(synonym.nameDTO.nameRelationshipAnnotations, FULL_TITLE_CACHE_TAGS));
        }

        return runs;
    }

    private static List<Run> htmlRuns(String htmlOrPlain) {
        return PrintPubNonNestedHtmlTokenConverter
                .toRuns(PrintPubNonNestedHtmlTokenizer.tokenize(htmlOrPlain));
    }

    private boolean hasValues(List<String> values) {
        return values != null && values.stream().anyMatch(StringUtils::isNotBlank);
    }

    private void appendAppendixField(StringBuilder line, String label, List<String> values) {

        if (line.length() > 0) {
            line.append("; ");
        }

        line.append(label).append(": ").append(joinValuesOrDash(values));
    }

    /**
     * Unnumbered appendix heading used while building; numbering is applied later
     * when more than one appendix is present.
     */
    private static String appendixTitle(String name) {
        return "Appendix: " + name;
    }

    /**
     * When {@code number} is non-null, rewrites the level-1 appendix header to
     * {@code Appendix N: …}. Otherwise returns {@code appendix} unchanged.
     */
    private static List<IPrintPubDocumentElement> withAppendixNumber(
            List<IPrintPubDocumentElement> appendix, Integer number) {

        if (number == null || appendix.isEmpty()) {
            return appendix;
        }

        List<IPrintPubDocumentElement> numbered = new ArrayList<>(appendix.size());
        boolean replaced = false;
        for (IPrintPubDocumentElement element : appendix) {
            if (!replaced && element instanceof PrintPubSectionHeaderElement header && header.getLevel() == 1) {
                String title = header.getTitle();
                if (title != null && title.startsWith("Appendix: ")) {
                    numbered.add(new PrintPubSectionHeaderElement(
                            "Appendix " + number + ": " + title.substring("Appendix: ".length()),
                            header.getLevel()));
                    replaced = true;
                    continue;
                }
            }
            numbered.add(element);
        }
        return numbered;
    }

    private String joinValuesOrDash(List<String> values) {

        if (values == null) {
            return "--";
        }

        String result = values.stream().filter(StringUtils::isNotBlank).map(String::trim)
                .collect(Collectors.joining(", "));

        return result.isEmpty() ? "--" : result;
    }

    private record SynonymModel(List<Run> runs, List<IPrintPubDocumentElement> additionalElements) {

        private SynonymModel {
            runs = List.copyOf(runs);
            additionalElements = List.copyOf(additionalElements);
        }
    }

    /**
     * Issues deterministic occurrence anchors in document order. Body rendering
     * and index collection must call {@link #next(UUID, UUID)} in the same
     * sequence for matching page backlinks.
     */
    static final class OccurrenceAnchorFactory {

        private final Map<String, Integer> counters = new HashMap<>();

        UUID next(UUID nameUuid, UUID taxonUuid) {

            if (nameUuid == null) {
                return null;
            }
            String key = nameUuid + "@" + Objects.toString(taxonUuid, "");
            int index = counters.getOrDefault(key, 0);
            counters.put(key, index + 1);
            return occurrenceAnchor(nameUuid, taxonUuid, index);
        }
    }

    private enum StatColumn {
        ACCEPTED("Accepted taxa") {
            @Override
            int value(StatisticsTotals totals) {
                return totals.accepted;
            }
        },
        SYNONYMS("Synonyms") {
            @Override
            int value(StatisticsTotals totals) {
                return totals.synonyms;
            }
        },
        MISAPPLICATIONS("Misapplied names") {
            @Override
            int value(StatisticsTotals totals) {
                return totals.misapplied;
            }
        },
        PRO_PARTE("Pro parte synonyms") {
            @Override
            int value(StatisticsTotals totals) {
                return totals.proParte;
            }
        },
        ORIGINAL_SPELLINGS("Original spellings") {
            @Override
            int value(StatisticsTotals totals) {
                return totals.originalSpellings;
            }
        };

        private final String header;

        StatColumn(String header) {
            this.header = header;
        }

        String header() {
            return header;
        }

        abstract int value(StatisticsTotals totals);
    }

    private enum StatKind {
        ACCEPTED, SYNONYM, MISAPPLIED, PRO_PARTE, ORIGINAL_SPELLING
    }

    private static final class StatisticsTotals {

        private int accepted;
        private int synonyms;
        private int misapplied;
        private int proParte;
        private int originalSpellings;
        private final Map<RankKey, StatisticsTotals> byRank = new TreeMap<>();
    }

    private record RankKey(int orderIndex, String label) implements Comparable<RankKey> {

        private static final RankKey UNKNOWN = new RankKey(Integer.MAX_VALUE, "Unknown");

        private static RankKey from(PrintPubNameDTO nameDto) {
            if (nameDto == null) {
                return UNKNOWN;
            }
            String label = StringUtils.isNotBlank(nameDto.rankLabel) ? nameDto.rankLabel.trim() : "Unknown";
            int order = nameDto.rankOrderIndex != null ? nameDto.rankOrderIndex : Integer.MAX_VALUE;
            return new RankKey(order, label);
        }

        @Override
        public int compareTo(RankKey other) {
            int byOrder = Integer.compare(this.orderIndex, other.orderIndex);
            if (byOrder != 0) {
                return byOrder;
            }
            return String.CASE_INSENSITIVE_ORDER.compare(this.label, other.label);
        }
    }

    /**
     * Aggregated scientific-name index row: display label plus ordered, unique
     * occurrence anchors (one per body appearance).
     */
    private static final class NameIndexEntry {

        private String scientificName;
        private List<TaggedText> taggedNameList;
        private final LinkedHashSet<UUID> occurrenceAnchors = new LinkedHashSet<>();

        private NameIndexEntry(PrintPubNameDTO nameDto) {
            mergeDisplay(nameDto);
        }

        private void mergeDisplay(PrintPubNameDTO nameDto) {
            if (nameDto == null) {
                return;
            }
            if (StringUtils.isBlank(scientificName) && StringUtils.isNotBlank(nameDto.scientificName)) {
                scientificName = nameDto.scientificName;
            }
            if ((taggedNameList == null || taggedNameList.isEmpty()) && nameDto.taggedNameList != null
                    && !nameDto.taggedNameList.isEmpty()) {
                taggedNameList = nameDto.taggedNameList;
            }
        }
    }
}
