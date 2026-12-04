/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.print.docbuilder;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import eu.etaxonomy.cdm.common.UTF8;
import eu.etaxonomy.cdm.io.print.PrintPubCitationRegistry;
import eu.etaxonomy.cdm.io.print.PrintPubExportState;
import eu.etaxonomy.cdm.io.print.compare.PrintPubFeatureKey;
import eu.etaxonomy.cdm.io.print.docmodel.IPrintPubDocumentElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubLabeledTextElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubParagraphElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.PrintPubTextRole;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;
import eu.etaxonomy.cdm.io.print.dto.PrintPubConceptRelationDTO;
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
 * This builder does not write elements to the state's processor. Instead, it
 * returns a list containing the complete document model.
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

        if (request.includeScientificNameIndex()) {
            elements.addAll(buildScientificNameIndex(request));
        }

        if (request.includeCommonNameIndex()) {
            elements.addAll(buildCommonNameIndex(request.taxa()));
        }

        if (request.includeIdentifierAppendix()) {
            elements.addAll(buildIdentifierAppendix(request));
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

        for (PrintPubTaxonSummaryDTO dto : request.taxa()) {
            if (dto != null) {
                elements.addAll(renderTaxon(request, citations, dto));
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
            PrintPubCitationRegistry citations, PrintPubTaxonSummaryDTO taxonDto) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(renderTaxonHeading(taxonDto));

        if (request.includeSynonyms()) {
            elements.addAll(renderSynonyms(request, citations, taxonDto));
        }

        elements.addAll(renderConceptRelations(request, taxonDto));

        elements.addAll(renderTaxonFacts(request, taxonDto));

        return elements;
    }

    private PrintPubTextRunElement renderTaxonHeading(PrintPubTaxonSummaryDTO taxonDto) {

        List<Run> runs = new ArrayList<>();

        PrintPubNameDTO nameDto = taxonDto.nameDTO;

        if (nameDto != null) {

            if (nameDto.uuid != null) {
                runs.add(new Run(RunType.REFERENCE_MARK, nameDto.uuid));
            }

            runs.addAll(runsFromTaggedNameForTitle(nameDto.taggedNameList));
        }

        if (StringUtils.isNotBlank(taxonDto.secReferenceCitation)) {
            runs.add(new Run(RunType.TEXT, ACC_SEC_MARKER + taxonDto.secReferenceCitation));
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
            PrintPubCitationRegistry citations, PrintPubTaxonSummaryDTO taxonDto) {

        List<IPrintPubDocumentElement> elements = new ArrayList<>();
        boolean oneLinePerHomotypicGroup = request.oneLinePerHomotypicGroup();

        // homotypic synonyms
        if (taxonDto.homotypicSynonymGroup != null) {
            PrintPubSynonymGroupDTO groupDto = taxonDto.homotypicSynonymGroup;
            boolean isHomotypicToAccepted = true;
            handleHomotypicGroup(request, groupDto, citations, elements, oneLinePerHomotypicGroup,
                    isHomotypicToAccepted);
        }

        // heterotypic synonyms
        for (PrintPubSynonymGroupDTO groupDto : taxonDto.heterotypicSynonymGroups) {
            boolean isHomotypicToAccepted = false;
            handleHomotypicGroup(request, groupDto, citations, elements, oneLinePerHomotypicGroup,
                    isHomotypicToAccepted);
        }

        return elements;
    }

    /**
     * Misapplied names and pro parte synonyms: one paragraph per relation,
     * using the pre-formatted {@link PrintPubConceptRelationDTO#taggedLabel}.
     */
    private List<IPrintPubDocumentElement> renderConceptRelations(PrintPubDocumentRequest request,
            PrintPubTaxonSummaryDTO taxonDto) {

        if (taxonDto.conceptRelations == null || taxonDto.conceptRelations.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();
        PrintPubTextRole role = request.indentSynonyms() ? PrintPubTextRole.SYNONYM_INDENT
                : PrintPubTextRole.SYNONYM;

        for (PrintPubConceptRelationDTO relation : taxonDto.conceptRelations) {
            List<Run> runs = conceptRelationRuns(relation);
            if (!runs.isEmpty()) {
                elements.add(new PrintPubTextRunElement(null, runs, role));
            }
        }

        return elements;
    }

    private List<Run> conceptRelationRuns(PrintPubConceptRelationDTO relation) {

        List<Run> runs = new ArrayList<>();

        if (relation.nameDTO != null && relation.nameDTO.uuid != null) {
            runs.add(new Run(RunType.REFERENCE_MARK, relation.nameDTO.uuid));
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
            boolean oneLinePerHomotypicGroup, boolean isHomotypicToAccepted) {

        boolean firstInGroup = !isHomotypicToAccepted;
        List<Run> runs = new ArrayList<>();
        List<IPrintPubDocumentElement> additionalElements = new ArrayList<>();
        for (PrintPubSynonymDTO synonym : groupDto.synonyms) {

            SynonymModel model = renderSingleSynonym(request, citations, firstInGroup, synonym,
                    oneLinePerHomotypicGroup);

            runs.addAll(model.runs());
            additionalElements.addAll(model.additionalElements());
            firstInGroup = false;
        }

        if (!runs.isEmpty()) {
            PrintPubTextRole role = request.indentSynonyms() ? PrintPubTextRole.SYNONYM_INDENT
                    : PrintPubTextRole.SYNONYM;

            elements.add(new PrintPubTextRunElement(null, runs, role));
        }

        if (StringUtils.isNotBlank(groupDto.typeSpecimenString)) {

            List<Run> typeRuns = PrintPubNonNestedHtmlTokenConverter
                    .toRuns(PrintPubNonNestedHtmlTokenizer.tokenize(groupDto.typeSpecimenString));

            if (!typeRuns.isEmpty()) {
                PrintPubTextRole role = request.indentTypeDesignations() ? PrintPubTextRole.TYPE_DESIGNATION_INDENT
                        : PrintPubTextRole.TYPE_DESIGNATION;

                additionalElements.add(new PrintPubTextRunElement(null, typeRuns, role));
            }
        }

        elements.addAll(additionalElements);
    }

    /**
     * Returns both the synonym runs and any separate model elements belonging to
     * the synonym, such as type-specimen paragraphs.
     */
    private SynonymModel renderSingleSynonym(PrintPubDocumentRequest request, PrintPubCitationRegistry citations,
            boolean firstInGroup, PrintPubSynonymDTO synonym, boolean oneLinePerHomotypicGroup) {
        String prefix;

        if (synonym.isInvalidDesignation) {
            prefix = INVALID_NAME_MARKER;
        } else if (firstInGroup) {
            prefix = SYNONYM_MARKER;
        } else {
            prefix = HOMOTYPIC_MARKER;
        }

        String synSecPart = "";

        if (request.includeSynonymConceptReferences() && StringUtils.isNotBlank(synonym.secReference)) {
            String citationSuffix = citations.incrementShortCitation(synonym.secReference);

            synSecPart = SYN_SEC_MARKER + synonym.secReference + citationSuffix;
        }

        boolean newLine = !firstInGroup && !oneLinePerHomotypicGroup;

        List<Run> runs = synonymRuns(synonym, prefix, synSecPart, newLine);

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
                runs.add(new Run(RunType.TEXT, " [" + String.join("; ", fact.citations) + "]"));
            }
        }

        return runs;
    }

    protected List<IPrintPubDocumentElement> buildBibliography(List<Reference> bibliography) {

        if (bibliography == null || bibliography.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement("Bibliography", 1));

        for (Reference reference : bibliography) {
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

        List<PrintPubNameDTO> names = scientificNameIndexDtosSorted(request).toList();

        if (names.isEmpty()) {
            return List.of();
        }

        List<IPrintPubDocumentElement> elements = new ArrayList<>();

        elements.add(new PrintPubPageBreakElement());
        elements.add(new PrintPubSectionHeaderElement("Index to Scientific Names", 1));

        for (PrintPubNameDTO nameDto : names) {
            List<Run> nameRuns = runsFromTaggedName(nameDto.taggedNameList, TITLE_CACHE_TAGS);
            if (nameRuns.isEmpty() && StringUtils.isNotBlank(nameDto.scientificName)) {
                nameRuns.add(new Run(RunType.ITALIC, nameDto.scientificName.trim()));
            }
            if (nameDto.uuid != null) {
                nameRuns.add(new Run(RunType.TEXT, "..."));
                nameRuns.add(new Run(RunType.PAGE_REFERENCE, nameDto.uuid));
            }
            elements.add(new PrintPubTextRunElement(nameRuns));
        }

        return elements;
    }

    /**
     * Names for the scientific name index, optionally including original
     * spellings. Appendix generation uses {@link #scientificNameDtosSorted}
     * without original spellings.
     */
    private Stream<PrintPubNameDTO> scientificNameIndexDtosSorted(PrintPubDocumentRequest request) {

        Stream<PrintPubNameDTO> baseNames = scientificNameDtosSorted(request.taxa());

        if (!request.includeOriginalSpellingsInIndex()) {
            return baseNames;
        }

        return baseNames
                .flatMap(name -> Stream.concat(Stream.of(name), originalSpellingDtos(name)))
                .filter(Objects::nonNull)
                .filter(name -> name.uuid != null || StringUtils.isNotBlank(name.scientificName)
                        || (name.taggedNameList != null && !name.taggedNameList.isEmpty()))
                .sorted((n1, n2) -> String.CASE_INSENSITIVE_ORDER.compare(
                        n1.scientificName == null ? "" : n1.scientificName,
                        n2.scientificName == null ? "" : n2.scientificName));
    }

    private Stream<PrintPubNameDTO> originalSpellingDtos(PrintPubNameDTO name) {

        if (name == null || name.originalSpellings == null || name.originalSpellings.isEmpty()) {
            return Stream.empty();
        }

        return name.originalSpellings.stream().filter(Objects::nonNull);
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
            List<Run> nameRuns = runsFromTaggedName(nameDto.taggedNameList, TITLE_CACHE_TAGS);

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
        elements.add(new PrintPubSectionHeaderElement("Appendix: Digital Identifiers", 1));
        elements.addAll(rows);

        return elements;
    }

    private boolean hasAnySelectedIdentifier(PrintPubNameDTO nameDto, PrintPubDocumentRequest request) {

        if (nameDto == null) {
            return false;
        }

        return request.includeWfoId() && hasValues(nameDto.wfoIds)
                || request.includeIpniId() && hasValues(nameDto.ipniIds)
                || request.includeProtologueUris() && hasValues(nameDto.links);
    }

    private List<Run> runsFromTaggedName(List<TaggedText> taggedName, EnumSet<TagEnum> supportedTags) {

        List<Run> runs = new ArrayList<>();
        boolean first = true;

        if (taggedName == null) {
            return runs;
        }

        for (TaggedText taggedText : taggedName) {

            if (!supportedTags.contains(taggedText.getType())) {
                continue;
            }
            String text = taggedText.getText();

            if (StringUtils.isEmpty(text)) {
                continue;
            }

            if (!first && needsSpaceBefore(text)) {
                runs.add(new Run(RunType.TEXT, " "));
            }

            first = false;

            RunType type = taggedText.getType() == TagEnum.name ? RunType.ITALIC : RunType.TEXT;

            runs.add(new Run(type, text));
        }

        return runs;
    }

    private List<Run> runsFromTaggedNameForTitle(List<TaggedText> taggedName) {

        List<Run> runs = new ArrayList<>();
        boolean first = true;

        if (taggedName == null) {
            return runs;
        }

        for (TaggedText taggedText : taggedName) {
            String text = taggedText.getText();

            if (StringUtils.isEmpty(text)) {
                continue;
            }

            if (!first && needsSpaceBefore(text)) {
                runs.add(new Run(RunType.TEXT, " "));
            }

            first = false;

            RunType type = taggedText.getType() == TagEnum.name ? RunType.BOLD_ITALIC : RunType.BOLD;

            runs.add(new Run(type, text));
        }

        return runs;
    }

    private List<Run> synonymRuns(PrintPubSynonymDTO synonym, String prefix, String suffix, boolean newLine) {

        List<Run> runs = new ArrayList<>();

        runs.add(new Run(newLine ? RunType.LINE_BREAK : RunType.TEXT, newLine ? "" : " "));

        runs.add(new Run(RunType.TEXT, prefix));

        runs.add(new Run(RunType.REFERENCE_MARK, synonym.nameDTO.uuid));
        List<Run> nameRuns = runsFromTaggedName(synonym.nameDTO.taggedNameList, FULL_TITLE_CACHE_TAGS);

        if (!nameRuns.isEmpty()) {
            runs.addAll(nameRuns);
        } else if (StringUtils.isNotBlank(synonym.titleCache)) {
            runs.add(new Run(RunType.TEXT, synonym.titleCache.trim()));
        }

        if (StringUtils.isNotEmpty(suffix)) {
            runs.add(new Run(RunType.TEXT, suffix));
        }

        return runs;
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

    private String joinValuesOrDash(List<String> values) {

        if (values == null) {
            return "--";
        }

        String result = values.stream().filter(StringUtils::isNotBlank).map(String::trim)
                .collect(Collectors.joining(", "));

        return result.isEmpty() ? "--" : result;
    }

    private boolean needsSpaceBefore(String text) {
        // Separators from TaxonRelationshipFormatter often already include a leading space
        return !Character.isWhitespace(text.charAt(0))
                && !text.startsWith(",")
                && !text.startsWith(";")
                && !text.startsWith(")");
    }

    private record SynonymModel(List<Run> runs, List<IPrintPubDocumentElement> additionalElements) {

        private SynonymModel {
            runs = List.copyOf(runs);
            additionalElements = List.copyOf(additionalElements);
        }
    }
}
