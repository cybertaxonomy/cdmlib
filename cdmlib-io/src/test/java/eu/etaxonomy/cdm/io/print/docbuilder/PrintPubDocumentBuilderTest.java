/**
 * Copyright (C) 2026 EDIT
 * European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version 1.1
 * See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.io.print.docbuilder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.common.UTF8;
import eu.etaxonomy.cdm.io.print.PrintPubExportConfigurator;
import eu.etaxonomy.cdm.io.print.PrintPubExportState;
import eu.etaxonomy.cdm.io.print.docmodel.IPrintPubDocumentElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubLabeledTextElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubPageBreakElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubColumnSectionElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubParagraphElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubSectionHeaderElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTableElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.PrintPubTextRole;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.Run;
import eu.etaxonomy.cdm.io.print.docmodel.PrintPubTextRunElement.RunType;
import eu.etaxonomy.cdm.io.print.dto.PrintPubConceptRelationDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubFactDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubNameDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubSynonymDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubSynonymGroupDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubTaxonHeadingLevel;
import eu.etaxonomy.cdm.io.print.dto.PrintPubTaxonSummaryDTO;
import eu.etaxonomy.cdm.model.reference.Reference;
import eu.etaxonomy.cdm.model.reference.ReferenceFactory;
import eu.etaxonomy.cdm.strategy.cache.TagEnum;
import eu.etaxonomy.cdm.strategy.cache.TaggedText;

/**
 * Unit tests for {@link PrintPubDocumentBuilder#buildLayout(PrintPubDocumentRequest)}.
 * <p>
 * Covers #10998: section order, taxon headings, synonym markers, fact grouping,
 * indices and appendix of the renderer-independent document model. Feature-tree
 * filtering/ordering is applied earlier in {@code PrintPubDtoMapper}; the builder
 * preserves the fact order it receives.
 *
 * @see <a href="https://dev.e-taxonomy.eu/redmine/issues/10998">#10998</a>
 */
public class PrintPubDocumentBuilderTest {

    private static final UUID TAXON_UUID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TAXON2_UUID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID ACCEPTED_UUID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID HOMOTYPIC_UUID = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID HETEROTYPIC_UUID = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UUID INVALID_UUID = UUID.fromString("dddddddd-dddd-dddd-dddd-dddddddddddd");
    private static final UUID MAN_UUID = UUID.fromString("eeeeeeee-eeee-eeee-eeee-eeeeeeeeeeee");
    private static final UUID FEATURE_UUID = UUID.fromString("ffffffff-ffff-ffff-ffff-ffffffffffff");
    private static final UUID ORIGINAL_UUID = UUID.fromString("99999999-9999-9999-9999-999999999999");

    private PrintPubDocumentBuilder builder;

    @BeforeEach
    public void setUp() {
        builder = new PrintPubDocumentBuilder();
    }

    @Test
    public void sectionOrderMatchesExportPipeline() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.commonNames = List.of("silver fir");
        taxon.nameDTO.wfoIds = List.of("WFO-1");

        Reference ref = ReferenceFactory.newGeneric();
        ref.setTitleCache("Smith 2020", true);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .documentTitle("Flora")
                        .taxa(List.of(taxon))
                        .bibliography(List.of(ref))
                        .includeScientificNameIndex(true)
                        .includeCommonNameIndex(true)
                        .includeAppendix(true)
                        .includeEmptyIds(true)
                        .includeWfoId(true)
                        .build());

        List<String> sectionTitles = layout.stream()
                .filter(PrintPubSectionHeaderElement.class::isInstance)
                .map(PrintPubSectionHeaderElement.class::cast)
                .map(PrintPubSectionHeaderElement::getTitle)
                .toList();

        assertEquals(List.of(
                "Flora",
                "Taxonomic Hierarchy",
                "Bibliography",
                "Index to Scientific Names",
                "Index to Common Names",
                "Appendix: Digital Identifiers"), sectionTitles);
    }

    @Test
    public void distributionAndCommonNameReferenceListsAppearAfterBibliography() {

        Reference bibRef = ReferenceFactory.newGeneric();
        bibRef.setTitleCache("Smith 2020", true);
        Reference distRef = ReferenceFactory.newGeneric();
        distRef.setTitleCache("Distribution Atlas 2019", true);
        Reference cnRef = ReferenceFactory.newGeneric();
        cnRef.setTitleCache("Vernacular Names 2018", true);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .documentTitle("Flora")
                        .taxa(List.of(acceptedTaxon()))
                        .bibliography(List.of(bibRef))
                        .distributionReferences(List.of(distRef))
                        .commonNameReferences(List.of(cnRef))
                        .includeDistributionReferenceList(true)
                        .includeCommonNameReferenceList(true)
                        .build());

        List<String> sectionTitles = layout.stream()
                .filter(PrintPubSectionHeaderElement.class::isInstance)
                .map(PrintPubSectionHeaderElement.class::cast)
                .map(PrintPubSectionHeaderElement::getTitle)
                .toList();

        assertEquals(List.of(
                "Flora",
                "Taxonomic Hierarchy",
                "Bibliography",
                "References for Distribution Data",
                "References for Common Names"), sectionTitles);
    }

    @Test
    public void buildLayoutViaExportStateAndConfigurator() {

        PrintPubExportConfigurator config = PrintPubExportConfigurator.NewInstance();
        config.setDocumentTitle("State Driven");
        config.setDoSynonyms(true);
        config.setGenerateScientificNameIndex(true);
        config.setGenerateCommonNameIndex(false);
        config.setAppendIdentifierList(false);

        PrintPubExportState state = new PrintPubExportState(config);
        PrintPubTaxonSummaryDTO taxon = taxonWithSynonyms();
        state.getTaxa().add(taxon);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(state.createDocumentRequest());

        assertEquals("State Driven",
                assertInstanceOf(PrintPubSectionHeaderElement.class, layout.get(0)).getTitle());
        assertTrue(indexOfSection(layout, "Taxonomic Hierarchy") >= 0);
        assertTrue(indexOfSection(layout, "Index to Scientific Names") >= 0);
        assertEquals(-1, indexOfSection(layout, "Index to Common Names"));
        assertEquals(-1, indexOfSection(layout, "Appendix: Digital Identifiers"));
        assertTrue(layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .anyMatch(e -> e.getRole() == PrintPubTextRole.SYNONYM));
    }

    @Test
    public void headerContainsTitleTaxonCountAndPageBreak() {

        PrintPubDocumentRequest request = PrintPubDocumentRequest.builder()
                .documentTitle("Flora Test")
                .taxa(List.of(acceptedTaxon()))
                .build();

        List<IPrintPubDocumentElement> layout = builder.buildLayout(request);

        PrintPubSectionHeaderElement title = assertInstanceOf(PrintPubSectionHeaderElement.class, layout.get(0));
        assertEquals("Flora Test", title.getTitle());
        assertEquals(1, title.getLevel());

        PrintPubParagraphElement count = assertInstanceOf(PrintPubParagraphElement.class, layout.get(1));
        assertEquals("Total Taxa: 1", count.getText());

        assertInstanceOf(PrintPubPageBreakElement.class, layout.get(2));
    }

    @Test
    public void blankDocumentTitleFallsBackToDefault() {

        PrintPubDocumentRequest request = PrintPubDocumentRequest.builder()
                .documentTitle("   ")
                .taxa(List.of())
                .build();

        List<IPrintPubDocumentElement> layout = builder.buildLayout(request);

        PrintPubSectionHeaderElement title = assertInstanceOf(PrintPubSectionHeaderElement.class, layout.get(0));
        assertEquals("Taxonomic Export", title.getTitle());
        assertEquals("Total Taxa: 0",
                assertInstanceOf(PrintPubParagraphElement.class, layout.get(1)).getText());
        assertFalse(layout.stream().anyMatch(e -> e instanceof PrintPubSectionHeaderElement h
                && "Taxonomic Hierarchy".equals(h.getTitle())));
    }

    @Test
    public void taxonHeadingUsesReferenceMarkBoldItalicNameAndSec() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.secReferenceCitation = "Smith 2020";

        List<IPrintPubDocumentElement> layout = builder.buildLayout(requestWith(taxon));

        PrintPubTextRunElement heading = firstTaxonHeading(layout);
        assertEquals(PrintPubTextRole.TAXON_NAME_LOWER, heading.getRole());

        List<Run> runs = heading.getRuns();
        assertEquals(RunType.REFERENCE_MARK, runs.get(0).type);
        assertEquals(PrintPubDocumentBuilder.occurrenceAnchor(ACCEPTED_UUID, TAXON_UUID, 0), runs.get(0).uuid);
        assertEquals(RunType.BOLD_ITALIC, runs.get(1).type);
        assertEquals("Abies alba", runs.get(1).text);
        assertTrue(runs.stream().anyMatch(r -> r.type == RunType.TEXT && " sec. ".equals(r.text)));
        assertTrue(runs.stream().anyMatch(r -> r.type == RunType.TEXT && "Smith 2020".equals(r.text)));
    }

    @Test
    public void taxonHeadingAppendsNameRelationshipAnnotationsBeforeSec() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.nameDTO.nameRelationshipAnnotations = List.of(
                TaggedText.NewSeparatorInstance(" ("),
                TaggedText.NewSeparatorInstance("non "),
                TaggedText.NewInstance(TagEnum.name, "Abies alba"),
                TaggedText.NewInstance(TagEnum.authors, "Mill."),
                TaggedText.NewSeparatorInstance(")"));
        taxon.secReferenceCitation = "Smith 2020";

        List<Run> runs = firstTaxonHeading(builder.buildLayout(requestWith(taxon))).getRuns();
        String text = runs.stream().map(r -> r.text == null ? "" : r.text).collect(Collectors.joining());

        assertTrue(text.contains("(non Abies alba Mill.)"), text);
        assertTrue(text.indexOf("(non ") < text.indexOf(" sec. "), text);
    }

    @Test
    public void secundumHtmlMarkupIsConvertedToRuns() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.secReferenceCitation = "Smith <i>et al.</i> 2020";

        PrintPubTaxonSummaryDTO withSyn = taxonWithSynonyms();
        withSyn.homotypicSynonymGroup.synonyms.get(0).secReference = "Miller <b>sensu</b> 1999";

        List<Run> headingRuns = firstTaxonHeading(builder.buildLayout(requestWith(taxon))).getRuns();
        assertTrue(headingRuns.stream().anyMatch(r -> r.type == RunType.TEXT && " sec. ".equals(r.text)));
        assertTrue(headingRuns.stream().anyMatch(r -> r.type == RunType.TEXT && "Smith ".equals(r.text)));
        assertTrue(headingRuns.stream().anyMatch(r -> r.type == RunType.ITALIC && "et al.".equals(r.text)));
        assertTrue(headingRuns.stream().anyMatch(r -> r.type == RunType.TEXT && " 2020".equals(r.text)));
        assertFalse(headingRuns.stream().anyMatch(r -> r.text != null && r.text.contains("<i>")),
                headingRuns.toString());

        List<IPrintPubDocumentElement> withSynonyms = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(withSyn))
                        .includeSynonyms(true)
                        .includeSynonymConceptReferences(true)
                        .oneLinePerHomotypicGroup(true)
                        .build());

        List<Run> synonymRuns = withSynonyms.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .flatMap(e -> e.getRuns().stream())
                .toList();

        assertTrue(synonymRuns.stream().anyMatch(r -> r.type == RunType.TEXT && " syn sec. ".equals(r.text)));
        assertTrue(synonymRuns.stream().anyMatch(r -> r.type == RunType.BOLD && "sensu".equals(r.text)));
        assertFalse(synonymRuns.stream().anyMatch(r -> r.text != null && r.text.contains("<b>")),
                synonymRuns.toString());
    }

    @Test
    public void higherRankUsesHigherTaxonNameRole() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.nameDTO.headingLevel = PrintPubTaxonHeadingLevel.HIGHER;

        PrintPubTextRunElement heading = firstTaxonHeading(builder.buildLayout(requestWith(taxon)));
        assertEquals(PrintPubTextRole.TAXON_NAME_HIGHER, heading.getRole());
    }

    @Test
    public void synonymsRenderMarkersAndAreSkippedWhenDisabled() {

        PrintPubTaxonSummaryDTO taxon = taxonWithSynonyms();

        List<IPrintPubDocumentElement> withSynonyms = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .includeSynonymConceptReferences(true)
                        .oneLinePerHomotypicGroup(true)
                        .build());

        List<PrintPubTextRunElement> synonymElements = withSynonyms.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .toList();

        assertFalse(synonymElements.isEmpty());

        String allText = synonymElements.stream()
                .flatMap(e -> e.getRuns().stream())
                .filter(r -> r.text != null)
                .map(r -> r.text)
                .collect(Collectors.joining());

        assertTrue(allText.contains(UTF8.IDENTICAL_TO.toString()), allText);
        assertTrue(allText.contains(UTF8.EQUALS_SIGN.toString()), allText);
        assertTrue(allText.contains(UTF8.MINUS.toString()), allText);
        assertTrue(allText.contains(" syn sec. Miller 1999"), allText);

        List<IPrintPubDocumentElement> withoutSynonyms = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(false)
                        .build());

        assertTrue(withoutSynonyms.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .noneMatch(e -> e.getRole() == PrintPubTextRole.SYNONYM));
    }

    @Test
    public void conceptRelationsAreRenderedAsSynonymParagraphs() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubConceptRelationDTO man = new PrintPubConceptRelationDTO();
        man.nameDTO = nameDto(MAN_UUID, "Abies balsamea");
        man.taggedLabel = List.of(
                TaggedText.NewInstance(TagEnum.separator, "–"),
                TaggedText.NewInstance(TagEnum.name, "Abies balsamea"),
                TaggedText.NewInstance(TagEnum.separator, " sensu "),
                TaggedText.NewInstance(TagEnum.authors, "auct."));
        taxon.conceptRelations.add(man);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .build());

        PrintPubTextRunElement relation = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .filter(e -> e.getRuns().stream()
                        .anyMatch(r -> r.type == RunType.REFERENCE_MARK
                                && PrintPubDocumentBuilder.occurrenceAnchor(MAN_UUID, TAXON_UUID, 0).equals(r.uuid)))
                .findFirst()
                .orElseThrow();

        String text = relation.getRuns().stream()
                .filter(r -> r.text != null)
                .map(r -> r.text)
                .collect(Collectors.joining());
        assertTrue(text.contains("Abies balsamea"), text);
        assertTrue(text.contains("auct."), text);
    }

    @Test
    public void misappliedNameTaggedLabelKeepsQuoteAndAuctNonSpacing() {

        // Mirrors TaxonRelationshipFormatter for MAN without sensu: − "Name" auct., non Author
        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubConceptRelationDTO man = new PrintPubConceptRelationDTO();
        man.kind = PrintPubConceptRelationDTO.Kind.MISAPPLIED;
        man.nameDTO = nameDto(MAN_UUID, "Syn alba");
        man.taggedLabel = List.of(
                TaggedText.NewInstance(TagEnum.symbol, "−"),
                TaggedText.NewSeparatorInstance(" \""),
                TaggedText.NewInstance(TagEnum.name, "Syn"),
                TaggedText.NewInstance(TagEnum.name, "alba"),
                TaggedText.NewPostSeparatorInstance("\""),
                TaggedText.NewWhitespaceInstance(),
                TaggedText.NewInstance(TagEnum.appendedPhrase, "auct."),
                TaggedText.NewSeparatorInstance(", non "),
                TaggedText.NewInstance(TagEnum.authors, "Mill."));
        taxon.conceptRelations.add(man);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .build());

        String text = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .filter(e -> e.getRuns().stream()
                        .anyMatch(r -> r.type == RunType.REFERENCE_MARK
                                && PrintPubDocumentBuilder.occurrenceAnchor(MAN_UUID, TAXON_UUID, 0).equals(r.uuid)))
                .findFirst()
                .orElseThrow()
                .getRuns().stream()
                .filter(r -> r.text != null)
                .map(r -> r.text)
                .collect(Collectors.joining());

        assertTrue(text.contains("\"Syn alba\""), text);
        assertFalse(text.contains("\" Syn"), text);
        assertFalse(text.contains("alba \""), text);
        assertTrue(text.contains("\" auct."), text);
        assertFalse(text.contains("\"  auct."), text);
        assertTrue(text.contains(", non Mill."), text);
        assertFalse(text.contains("non  Mill."), text);
    }

    @Test
    public void factsDistributionCommonNamesAndCitations() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.distributionString = "Europe";
        taxon.commonNameString = "silver fir";

        PrintPubFactDTO fact1 = new PrintPubFactDTO();
        fact1.featureUuid = FEATURE_UUID;
        fact1.label = "Habitat";
        fact1.text = "montane forests";
        fact1.citations = List.of("Smith 2020");

        PrintPubFactDTO fact2 = new PrintPubFactDTO();
        fact2.featureUuid = FEATURE_UUID;
        fact2.label = "Habitat";
        fact2.text = "rocky slopes";

        taxon.facts.add(fact1);
        taxon.facts.add(fact2);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .indentFacts(true)
                        .build());

        PrintPubLabeledTextElement distribution = layout.stream()
                .filter(PrintPubLabeledTextElement.class::isInstance)
                .map(PrintPubLabeledTextElement.class::cast)
                .filter(e -> "Distribution".equals(e.getLabel()))
                .findFirst()
                .orElseThrow();
        assertEquals("Europe", distribution.getText());

        PrintPubLabeledTextElement commonNames = layout.stream()
                .filter(PrintPubLabeledTextElement.class::isInstance)
                .map(PrintPubLabeledTextElement.class::cast)
                .filter(e -> "Common Names".equals(e.getLabel()))
                .findFirst()
                .orElseThrow();
        assertEquals("silver fir", commonNames.getText());

        PrintPubTextRunElement habitat = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> "Habitat".equals(e.getLabel()))
                .findFirst()
                .orElseThrow();
        assertEquals(PrintPubTextRole.FACT_GROUP_INDENT, habitat.getRole());

        String habitatText = habitat.getRuns().stream()
                .filter(r -> r.text != null)
                .map(r -> r.text)
                .collect(Collectors.joining());
        assertTrue(habitatText.contains("montane forests"), habitatText);
        assertTrue(habitatText.contains("[Smith 2020]"), habitatText);
        assertTrue(habitatText.contains("rocky slopes"), habitatText);
    }

    @Test
    public void bibliographyStartsOnNewPage() {

        Reference ref = ReferenceFactory.newGeneric();
        ref.setTitleCache("Smith, A. 2020. Trees.", true);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(acceptedTaxon()))
                        .bibliography(List.of(ref))
                        .build());

        int bibIndex = indexOfSection(layout, "Bibliography");
        assertTrue(bibIndex > 0);
        assertInstanceOf(PrintPubPageBreakElement.class, layout.get(bibIndex - 1));

        PrintPubTextRunElement entry = assertInstanceOf(PrintPubTextRunElement.class, layout.get(bibIndex + 1));
        assertEquals(PrintPubTextRole.BIBLIOGRAPHY, entry.getRole());
        assertEquals("Smith, A. 2020. Trees.", entry.getRuns().get(0).text);
    }

    @Test
    public void scientificNameIndexContainsSortedNamesWithPageReferences() {

        PrintPubTaxonSummaryDTO taxon = taxonWithSynonyms();

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .includeScientificNameIndex(true)
                        .build());

        int indexStart = indexOfSection(layout, "Index to Scientific Names");
        assertTrue(indexStart > 0);
        assertInstanceOf(PrintPubPageBreakElement.class, layout.get(indexStart - 1));

        List<PrintPubTextRunElement> indexEntries = scientificIndexEntries(layout);
        assertFalse(indexEntries.isEmpty());

        List<String> names = scientificIndexNames(layout);

        List<String> sorted = names.stream().sorted(String.CASE_INSENSITIVE_ORDER).toList();
        assertEquals(sorted, names);

        assertTrue(indexEntries.stream().allMatch(e -> e.getRole() == PrintPubTextRole.SCIENTIFIC_NAME_INDEX));
        assertTrue(indexEntries.stream().allMatch(e -> e.getRuns().stream()
                .anyMatch(r -> r.type == RunType.PAGE_REFERENCE && r.uuid != null)));
        assertTrue(indexEntries.stream().allMatch(e -> e.getRuns().stream()
                .anyMatch(r -> r.type == RunType.DOT_LEADER)));
    }

    @Test
    public void scientificNameIndexIncludesOriginalSpellingsWhenEnabled() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubNameDTO original = nameDto(ORIGINAL_UUID, "Abies albe");
        taxon.nameDTO.originalSpellings.add(original);

        UUID expectedAnchor = PrintPubDocumentBuilder.occurrenceAnchor(ACCEPTED_UUID, TAXON_UUID, 0);

        List<IPrintPubDocumentElement> withOriginals = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeScientificNameIndex(true)
                        .includeOriginalSpellingsInIndex(true)
                        .build());

        List<String> namesWith = scientificIndexNames(withOriginals);
        assertTrue(namesWith.contains("Abies alba"), namesWith.toString());
        assertTrue(namesWith.contains("Abies albe"), namesWith.toString());

        PrintPubTextRunElement originalEntry = scientificIndexEntries(withOriginals).stream()
                .filter(e -> e.getRuns().stream()
                        .anyMatch(r -> r.text != null && r.text.contains("Abies albe")))
                .findFirst()
                .orElseThrow();
        assertTrue(originalEntry.getRuns().stream()
                .anyMatch(r -> r.type == RunType.PAGE_REFERENCE && expectedAnchor.equals(r.uuid)));

        List<IPrintPubDocumentElement> withoutOriginals = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeScientificNameIndex(true)
                        .includeOriginalSpellingsInIndex(false)
                        .build());
        assertFalse(scientificIndexNames(withoutOriginals).contains("Abies albe"));
    }

    @Test
    public void scientificNameIndexOmitsEmbeddedOriginalSpellingFromTaggedFullTitle() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        // Mimics NameCacheStrategyBase.addOriginalSpelling() inside getTaggedFullTitle()
        taxon.nameDTO.taggedNameList = List.of(
                TaggedText.NewInstance(TagEnum.name, "Jordania"),
                TaggedText.NewInstance(TagEnum.name, "jj"),
                TaggedText.NewInstance(TagEnum.authors, "Boiss."),
                TaggedText.NewInstance(TagEnum.nameInSourceSeparator, " [as \""),
                TaggedText.NewInstance(TagEnum.name, "jej"),
                TaggedText.NewInstance(TagEnum.nameInSourceSeparator, "\"]"));

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeScientificNameIndex(true)
                        .includeOriginalSpellingsInIndex(false)
                        .build());

        List<String> names = scientificIndexNames(layout);
        assertTrue(names.stream().anyMatch(n -> n.contains("Jordania") && n.contains("Boiss.")),
                names.toString());
        assertFalse(names.stream().anyMatch(n -> n.contains("jej")), names.toString());
        assertFalse(names.stream().anyMatch(n -> n.contains("[as")), names.toString());
    }

    @Test
    public void scientificNameIndexAggregatesMultiplePagesForSameMisappliedName() {

        PrintPubTaxonSummaryDTO taxon1 = acceptedTaxon();
        taxon1.uuid = TAXON_UUID;
        taxon1.nameDTO = nameDto(ACCEPTED_UUID, "Abies alba");

        PrintPubConceptRelationDTO man1 = new PrintPubConceptRelationDTO();
        man1.nameDTO = nameDto(MAN_UUID, "Abies balsamea");
        man1.taggedLabel = List.of(TaggedText.NewInstance(TagEnum.name, "Abies balsamea"));
        taxon1.conceptRelations.add(man1);

        PrintPubTaxonSummaryDTO taxon2 = new PrintPubTaxonSummaryDTO();
        taxon2.uuid = TAXON2_UUID;
        taxon2.nameDTO = nameDto(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaab"), "Abies nordmanniana");
        PrintPubConceptRelationDTO man2 = new PrintPubConceptRelationDTO();
        man2.nameDTO = nameDto(MAN_UUID, "Abies balsamea");
        man2.taggedLabel = List.of(TaggedText.NewInstance(TagEnum.name, "Abies balsamea"));
        taxon2.conceptRelations.add(man2);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon1, taxon2))
                        .includeScientificNameIndex(true)
                        .build());

        UUID anchor1 = PrintPubDocumentBuilder.occurrenceAnchor(MAN_UUID, TAXON_UUID, 0);
        UUID anchor2 = PrintPubDocumentBuilder.occurrenceAnchor(MAN_UUID, TAXON2_UUID, 0);

        // Distinct occurrence marks in the body
        List<UUID> bodyMarks = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .flatMap(e -> e.getRuns().stream())
                .filter(r -> r.type == RunType.REFERENCE_MARK)
                .map(r -> r.uuid)
                .filter(uuid -> anchor1.equals(uuid) || anchor2.equals(uuid))
                .toList();
        assertEquals(List.of(anchor1, anchor2), bodyMarks);

        PrintPubTextRunElement manIndex = scientificIndexEntries(layout).stream()
                .filter(e -> e.getRuns().stream()
                        .anyMatch(r -> r.text != null && r.text.contains("Abies balsamea")))
                .findFirst()
                .orElseThrow();

        List<UUID> pageRefs = manIndex.getRuns().stream()
                .filter(r -> r.type == RunType.PAGE_REFERENCE)
                .map(r -> r.uuid)
                .toList();
        assertEquals(List.of(anchor1, anchor2), pageRefs);
        assertTrue(manIndex.getRuns().stream().anyMatch(r -> r.type == RunType.TEXT && ", ".equals(r.text)));
    }

    @Test
    public void sameMisappliedNameTwiceUnderOneTaxonGetsDistinctAnchors() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();

        PrintPubConceptRelationDTO manSensuA = new PrintPubConceptRelationDTO();
        manSensuA.nameDTO = nameDto(MAN_UUID, "Abies balsamea");
        manSensuA.taggedLabel = List.of(
                TaggedText.NewInstance(TagEnum.name, "Abies balsamea"),
                TaggedText.NewInstance(TagEnum.separator, " sensu "),
                TaggedText.NewInstance(TagEnum.authors, "Auct. A"));

        PrintPubConceptRelationDTO manSensuB = new PrintPubConceptRelationDTO();
        manSensuB.nameDTO = nameDto(MAN_UUID, "Abies balsamea");
        manSensuB.taggedLabel = List.of(
                TaggedText.NewInstance(TagEnum.name, "Abies balsamea"),
                TaggedText.NewInstance(TagEnum.separator, " sensu "),
                TaggedText.NewInstance(TagEnum.authors, "Auct. B"));

        taxon.conceptRelations.add(manSensuA);
        taxon.conceptRelations.add(manSensuB);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeScientificNameIndex(true)
                        .build());

        UUID anchor0 = PrintPubDocumentBuilder.occurrenceAnchor(MAN_UUID, TAXON_UUID, 0);
        UUID anchor1 = PrintPubDocumentBuilder.occurrenceAnchor(MAN_UUID, TAXON_UUID, 1);

        List<UUID> bodyMarks = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .flatMap(e -> e.getRuns().stream())
                .filter(r -> r.type == RunType.REFERENCE_MARK)
                .map(r -> r.uuid)
                .filter(uuid -> anchor0.equals(uuid) || anchor1.equals(uuid))
                .toList();
        assertEquals(List.of(anchor0, anchor1), bodyMarks);

        PrintPubTextRunElement manIndex = scientificIndexEntries(layout).stream()
                .filter(e -> e.getRuns().stream()
                        .anyMatch(r -> r.text != null && r.text.contains("Abies balsamea")))
                .findFirst()
                .orElseThrow();
        assertEquals(List.of(anchor0, anchor1), manIndex.getRuns().stream()
                .filter(r -> r.type == RunType.PAGE_REFERENCE)
                .map(r -> r.uuid)
                .toList());
    }

    @Test
    public void appendicesAreNumberedOnlyWhenMoreThanOneIsPresent() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.nameDTO.wfoIds = List.of("WFO-0000001");

        List<IPrintPubDocumentElement> both = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeAppendix(true)
                        .includeEmptyIds(true)
                        .includeWfoId(true)
                        .includeStatisticsAppendix(true)
                        .build());

        assertTrue(indexOfSection(both, "Appendix 1: Digital Identifiers") > 0);
        assertTrue(indexOfSection(both, "Appendix 2: Statistics") > 0);
        assertEquals(-1, indexOfSection(both, "Appendix: Digital Identifiers"));
        assertEquals(-1, indexOfSection(both, "Appendix: Statistics"));

        List<IPrintPubDocumentElement> onlyStats = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeStatisticsAppendix(true)
                        .build());
        assertTrue(indexOfSection(onlyStats, "Appendix: Statistics") > 0);
        assertEquals(-1, indexOfSection(onlyStats, "Appendix 1: Statistics"));
    }

    @Test
    public void statisticsAppendixShowsTotalsAndOmitsZeroOptionalCounts() {

        PrintPubTaxonSummaryDTO taxon = taxonWithSynonyms();
        PrintPubConceptRelationDTO man = new PrintPubConceptRelationDTO();
        man.kind = PrintPubConceptRelationDTO.Kind.MISAPPLIED;
        man.nameDTO = nameDto(MAN_UUID, "Abies balsamea");
        man.nameDTO.rankLabel = "Species";
        man.nameDTO.rankOrderIndex = 70;
        taxon.conceptRelations.add(man);

        PrintPubNameDTO original = nameDto(ORIGINAL_UUID, "Abies albe");
        original.rankLabel = "Species";
        original.rankOrderIndex = 70;
        taxon.nameDTO.originalSpellings.add(original);
        taxon.nameDTO.rankLabel = "Species";
        taxon.nameDTO.rankOrderIndex = 70;

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .includeStatisticsAppendix(true)
                        .build());

        int stats = indexOfSection(layout, "Appendix: Statistics");
        assertTrue(stats > 0);
        assertInstanceOf(PrintPubPageBreakElement.class, layout.get(stats - 1));

        List<String> paragraphs = paragraphsAfter(layout, stats);
        assertTrue(paragraphs.contains("Accepted taxa: 1"), paragraphs.toString());
        assertTrue(paragraphs.contains("Synonyms: 3"), paragraphs.toString());
        assertTrue(paragraphs.contains("Misapplied names: 1"), paragraphs.toString());
        assertFalse(paragraphs.stream().anyMatch(p -> p.startsWith("Pro parte synonyms:")), paragraphs.toString());
        assertTrue(paragraphs.contains("Original spellings: 1"), paragraphs.toString());
    }

    @Test
    public void statisticsAppendixByRankSplitsCounts() {

        PrintPubTaxonSummaryDTO speciesTaxon = acceptedTaxon();
        speciesTaxon.nameDTO.rankLabel = "Species";
        speciesTaxon.nameDTO.rankOrderIndex = 70;

        PrintPubTaxonSummaryDTO genusTaxon = new PrintPubTaxonSummaryDTO();
        genusTaxon.uuid = TAXON2_UUID;
        genusTaxon.nameDTO = nameDto(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaab"), "Abies");
        genusTaxon.nameDTO.rankLabel = "Genus";
        genusTaxon.nameDTO.rankOrderIndex = 50;

        PrintPubConceptRelationDTO pp = new PrintPubConceptRelationDTO();
        pp.kind = PrintPubConceptRelationDTO.Kind.PRO_PARTE;
        pp.nameDTO = nameDto(MAN_UUID, "Abies balsamea");
        pp.nameDTO.rankLabel = "Species";
        pp.nameDTO.rankOrderIndex = 70;
        speciesTaxon.conceptRelations.add(pp);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(genusTaxon, speciesTaxon))
                        .includeStatisticsAppendix(true)
                        .statisticsByRank(true)
                        .build());

        assertEquals(-1, indexOfSection(layout, "Overall"));
        assertEquals(-1, indexOfSection(layout, "By rank"));

        int stats = indexOfSection(layout, "Appendix: Statistics");
        assertTrue(stats > 0);
        PrintPubTableElement table = assertInstanceOf(PrintPubTableElement.class, layout.get(stats + 1));

        assertEquals("Rank", table.getCornerHeader());
        assertEquals(List.of("Accepted taxa", "Synonyms", "Pro parte synonyms"), table.getColumnHeaders());
        assertEquals(List.of("Genus", "Species", "Total"), table.getRowLabels());
        assertEquals(List.of(
                List.of("1", "0", "0"),
                List.of("1", "0", "1"),
                List.of("2", "0", "1")), table.getData());
    }

    @Test
    public void commonNameIndexIsSortedUniqueAndSkippedWhenEmpty() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.commonNames = List.of("silver fir", "Tanne", "silver fir");

        List<IPrintPubDocumentElement> withIndex = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeCommonNameIndex(true)
                        .build());

        int indexStart = indexOfSection(withIndex, "Index to Common Names");
        assertTrue(indexStart > 0);

        List<String> names = new ArrayList<>();
        for (int i = indexStart + 1; i < withIndex.size(); i++) {
            if (!(withIndex.get(i) instanceof PrintPubParagraphElement paragraph)) {
                break;
            }
            names.add(paragraph.getText());
        }
        assertEquals(List.of("silver fir", "Tanne"), names);

        PrintPubTaxonSummaryDTO noCommon = acceptedTaxon();
        List<IPrintPubDocumentElement> withoutNames = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(noCommon))
                        .includeCommonNameIndex(true)
                        .build());
        assertEquals(-1, indexOfSection(withoutNames, "Index to Common Names"));
    }

    @Test
    public void identifierAppendixIncludesSelectedIdsAndOmitsEmptyWhenConfigured() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        taxon.nameDTO.wfoIds = List.of("WFO-0000001");
        taxon.nameDTO.ipniIds = List.of();
        taxon.nameDTO.links = List.of("https://example.org/protologue");

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeAppendix(true)
                        .includeEmptyIds(false)
                        .includeWfoId(true)
                        .includeIpniId(true)
                        .includeProtologueUris(true)
                        .build());

        int appendixStart = indexOfSection(layout, "Appendix: Digital Identifiers");
        assertTrue(appendixStart > 0);
        assertInstanceOf(PrintPubPageBreakElement.class, layout.get(appendixStart - 1));

        PrintPubTextRunElement row = assertInstanceOf(PrintPubTextRunElement.class, layout.get(appendixStart + 1));
        String rowText = row.getRuns().stream()
                .filter(r -> r.text != null)
                .map(r -> r.text)
                .collect(Collectors.joining());
        assertTrue(rowText.contains("Abies alba"), rowText);
        assertTrue(rowText.contains("WFO: WFO-0000001"), rowText);
        assertTrue(rowText.contains("IPNI: --"), rowText);
        assertTrue(rowText.contains("URL: https://example.org/protologue"), rowText);

        PrintPubTaxonSummaryDTO emptyIds = acceptedTaxon();
        List<IPrintPubDocumentElement> skipped = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(emptyIds))
                        .includeAppendix(true)
                        .includeEmptyIds(false)
                        .includeWfoId(true)
                        .build());
        assertEquals(-1, indexOfSection(skipped, "Appendix: Digital Identifiers"));
    }

    @Test
    public void factGroupsPreserveEncounterOrderAndCombineSameFeature() {

        UUID habitatUuid = UUID.fromString("11111111-1111-1111-1111-111111111111");
        UUID ecologyUuid = UUID.fromString("22222222-2222-2222-2222-222222222222");

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();

        PrintPubFactDTO ecology = new PrintPubFactDTO();
        ecology.featureUuid = ecologyUuid;
        ecology.label = "Ecology";
        ecology.text = "shade";

        PrintPubFactDTO habitatA = new PrintPubFactDTO();
        habitatA.featureUuid = habitatUuid;
        habitatA.label = "Habitat";
        habitatA.text = "forest";

        PrintPubFactDTO habitatB = new PrintPubFactDTO();
        habitatB.featureUuid = habitatUuid;
        habitatB.label = "Habitat";
        habitatB.text = "slope";

        taxon.facts.addAll(List.of(ecology, habitatA, habitatB));

        List<String> factLabels = builder.buildLayout(requestWith(taxon)).stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.FACT_GROUP
                        || e.getRole() == PrintPubTextRole.FACT_GROUP_INDENT)
                .map(PrintPubTextRunElement::getLabel)
                .toList();

        assertEquals(List.of("Ecology", "Habitat"), factLabels);

        PrintPubTextRunElement habitat = builder.buildLayout(requestWith(taxon)).stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> "Habitat".equals(e.getLabel()))
                .findFirst()
                .orElseThrow();
        String habitatText = habitat.getRuns().stream()
                .filter(r -> r.text != null)
                .map(r -> r.text)
                .collect(Collectors.joining());
        assertTrue(habitatText.contains("forest"), habitatText);
        assertTrue(habitatText.contains("slope"), habitatText);
    }

    @Test
    public void oneLineHomotypicGroupInsertsSpaceBeforeSubsequentSynonyms() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubSynonymGroupDTO hetero = new PrintPubSynonymGroupDTO();
        hetero.synonyms.add(synonym(HETEROTYPIC_UUID, "Abies pectinata", false));
        hetero.synonyms.add(synonym(INVALID_UUID, "Abies alba var. invalid", true));
        taxon.heterotypicSynonymGroups.add(hetero);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .oneLinePerHomotypicGroup(true)
                        .build());

        String synonymText = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .findFirst()
                .orElseThrow()
                .getRuns().stream()
                .filter(r -> r.text != null)
                .map(r -> r.text)
                .collect(Collectors.joining());

        assertTrue(synonymText.contains(" " + UTF8.MINUS), synonymText);
        assertFalse(synonymText.contains(UTF8.EQUALS_SIGN + "Abies"), synonymText);
    }

    @Test
    public void multiLineHomotypicGroupInsertsLineBreakBetweenSynonyms() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubSynonymGroupDTO hetero = new PrintPubSynonymGroupDTO();
        hetero.synonyms.add(synonym(HETEROTYPIC_UUID, "Abies pectinata", false));
        hetero.synonyms.add(synonym(INVALID_UUID, "Abies alba var. invalid", true));
        taxon.heterotypicSynonymGroups.add(hetero);

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .oneLinePerHomotypicGroup(false)
                        .build());

        PrintPubTextRunElement synonymParagraph = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .findFirst()
                .orElseThrow();

        assertTrue(synonymParagraph.getRuns().stream().anyMatch(r -> r.type == RunType.LINE_BREAK));
    }

    @Test
    public void acceptedHomotypicSynonymDoesNotStartWithBlankLine() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubSynonymGroupDTO homo = new PrintPubSynonymGroupDTO();
        homo.synonyms.add(synonym(HOMOTYPIC_UUID, "Abies pectinata", false));
        homo.synonyms.add(synonym(INVALID_UUID, "Abies alba var. invalid", true));
        taxon.homotypicSynonymGroup = homo;

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .oneLinePerHomotypicGroup(false)
                        .build());

        PrintPubTextRunElement synonymParagraph = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .findFirst()
                .orElseThrow();

        // Must not lead with LINE_BREAK (that was a blank line under the accepted name)
        assertTrue(synonymParagraph.getRuns().get(0).type != RunType.LINE_BREAK,
                synonymParagraph.getRuns().toString());
        // Still break between the two synonyms inside the paragraph
        assertTrue(synonymParagraph.getRuns().stream().anyMatch(r -> r.type == RunType.LINE_BREAK));
    }

    @Test
    public void typeSpecimenIsRenderedAsTypeDesignationParagraph() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubSynonymGroupDTO group = new PrintPubSynonymGroupDTO();
        group.synonyms.add(synonym(HOMOTYPIC_UUID, "Abies pectinata", false));
        group.specimenTypeString = "Holotype: Germany";
        taxon.homotypicSynonymGroup = group;

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .indentTypeDesignations(true)
                        .build());

        PrintPubTextRunElement typeElement = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .filter(e -> e.getRole() == PrintPubTextRole.TYPE_DESIGNATION_INDENT)
                .findFirst()
                .orElseThrow();

        assertEquals("Holotype: Germany", typeElement.getRuns().get(0).text);
    }

    @Test
    public void inlineTypeInformationIsAppendedToHomotypicGroupParagraph() {

        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();
        PrintPubSynonymGroupDTO group = new PrintPubSynonymGroupDTO();
        group.synonyms.add(synonym(HOMOTYPIC_UUID, "Abies pectinata", false));
        group.specimenTypeString = "Holotype: Germany";
        group.nameTypeString = "Type: Abies alba";
        group.freetextTypeString = "Type statement";
        taxon.homotypicSynonymGroup = group;

        List<IPrintPubDocumentElement> layout = builder.buildLayout(
                PrintPubDocumentRequest.builder()
                        .taxa(List.of(taxon))
                        .includeSynonyms(true)
                        .oneLinePerHomotypicGroup(true)
                        .inlineSpecimenTypeInformation(true)
                        .inlineNameTypeInformation(false)
                        .inlineFreetextTypeInformation(true)
                        .build());

        List<PrintPubTextRunElement> textElements = layout.stream()
                .filter(PrintPubTextRunElement.class::isInstance)
                .map(PrintPubTextRunElement.class::cast)
                .collect(Collectors.toList());

        PrintPubTextRunElement synonymParagraph = textElements.stream()
                .filter(e -> e.getRole() == PrintPubTextRole.SYNONYM)
                .findFirst()
                .orElseThrow();

        String synonymText = synonymParagraph.getRuns().stream()
                .filter(r -> r.type == RunType.TEXT)
                .map(r -> r.text)
                .collect(Collectors.joining());
        assertTrue(synonymText.contains("Holotype: Germany"));
        assertTrue(synonymText.contains("Type statement"));
        assertFalse(synonymText.contains("Type: Abies alba"));

        PrintPubTextRunElement nameTypeParagraph = textElements.stream()
                .filter(e -> e.getRole() == PrintPubTextRole.TYPE_DESIGNATION
                        || e.getRole() == PrintPubTextRole.TYPE_DESIGNATION_INDENT)
                .findFirst()
                .orElseThrow();
        assertEquals("Type: Abies alba", nameTypeParagraph.getRuns().get(0).text);
    }

    // ────────────────────────── helpers ──────────────────────────

    private static PrintPubDocumentRequest requestWith(PrintPubTaxonSummaryDTO taxon) {
        return PrintPubDocumentRequest.builder().taxa(List.of(taxon)).build();
    }

    private static PrintPubTaxonSummaryDTO acceptedTaxon() {
        PrintPubTaxonSummaryDTO taxon = new PrintPubTaxonSummaryDTO();
        taxon.uuid = TAXON_UUID;
        taxon.nameDTO = nameDto(ACCEPTED_UUID, "Abies alba");
        taxon.nameDTO.headingLevel = PrintPubTaxonHeadingLevel.LOWER;
        return taxon;
    }

    private static PrintPubTaxonSummaryDTO taxonWithSynonyms() {
        PrintPubTaxonSummaryDTO taxon = acceptedTaxon();

        PrintPubSynonymGroupDTO homo = new PrintPubSynonymGroupDTO();
        PrintPubSynonymDTO homoSyn = synonym(HOMOTYPIC_UUID, "Pinus picea", false);
        homoSyn.secReference = "Miller 1999";
        homo.synonyms.add(homoSyn);
        taxon.homotypicSynonymGroup = homo;

        PrintPubSynonymGroupDTO hetero = new PrintPubSynonymGroupDTO();
        hetero.synonyms.add(synonym(HETEROTYPIC_UUID, "Abies pectinata", false));
        hetero.synonyms.add(synonym(INVALID_UUID, "Abies alba var. invalid", true));
        taxon.heterotypicSynonymGroups.add(hetero);

        return taxon;
    }

    private static PrintPubSynonymDTO synonym(UUID uuid, String name, boolean invalid) {
        PrintPubSynonymDTO synonym = new PrintPubSynonymDTO();
        synonym.nameDTO = nameDto(uuid, name);
        synonym.titleCache = name;
        synonym.isInvalidDesignation = invalid;
        return synonym;
    }

    private static PrintPubNameDTO nameDto(UUID uuid, String scientificName) {
        PrintPubNameDTO name = new PrintPubNameDTO();
        name.uuid = uuid;
        name.scientificName = scientificName;
        name.taggedNameList = List.of(TaggedText.NewInstance(TagEnum.name, scientificName));
        return name;
    }

    private static PrintPubTextRunElement firstTaxonHeading(List<IPrintPubDocumentElement> layout) {
        int hierarchy = indexOfSection(layout, "Taxonomic Hierarchy");
        assertTrue(hierarchy >= 0);
        return assertInstanceOf(PrintPubTextRunElement.class, layout.get(hierarchy + 1));
    }

    private static int indexOfSection(List<IPrintPubDocumentElement> layout, String title) {
        for (int i = 0; i < layout.size(); i++) {
            if (layout.get(i) instanceof PrintPubSectionHeaderElement header
                    && title.equals(header.getTitle())) {
                return i;
            }
        }
        return -1;
    }

    private static List<PrintPubTextRunElement> scientificIndexEntries(List<IPrintPubDocumentElement> layout) {
        int indexStart = indexOfSection(layout, "Index to Scientific Names");
        assertTrue(indexStart >= 0);
        assertTrue(indexStart + 1 < layout.size());
        PrintPubColumnSectionElement section = assertInstanceOf(
                PrintPubColumnSectionElement.class, layout.get(indexStart + 1));
        assertEquals(2, section.getColumnCount());
        List<PrintPubTextRunElement> entries = new ArrayList<>();
        for (IPrintPubDocumentElement child : section.getChildren()) {
            PrintPubTextRunElement textRun = assertInstanceOf(PrintPubTextRunElement.class, child);
            assertEquals(PrintPubTextRole.SCIENTIFIC_NAME_INDEX, textRun.getRole());
            entries.add(textRun);
        }
        return entries;
    }

    private static List<String> scientificIndexNames(List<IPrintPubDocumentElement> layout) {
        return scientificIndexEntries(layout).stream()
                .map(e -> {
                    StringBuilder name = new StringBuilder();
                    for (Run run : e.getRuns()) {
                        if (run.type == RunType.DOT_LEADER || run.type == RunType.PAGE_REFERENCE) {
                            break;
                        }
                        if ((run.type == RunType.ITALIC || run.type == RunType.TEXT) && run.text != null) {
                            name.append(run.text);
                        }
                    }
                    return name.toString();
                })
                .toList();
    }

    private static List<String> paragraphsAfter(List<IPrintPubDocumentElement> layout, int sectionIndex) {
        List<String> paragraphs = new ArrayList<>();
        for (int i = sectionIndex + 1; i < layout.size(); i++) {
            if (layout.get(i) instanceof PrintPubParagraphElement paragraph) {
                paragraphs.add(paragraph.getText());
            }
        }
        return paragraphs;
    }
}
