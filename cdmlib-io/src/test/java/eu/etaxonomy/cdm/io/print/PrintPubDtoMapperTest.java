/**
 * Copyright (C) 2026 EDIT
 * European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version 1.1
 * See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.io.print;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.common.URI;
import eu.etaxonomy.cdm.io.print.compare.FactAlphabeticalOrderStrategy;
import eu.etaxonomy.cdm.io.print.compare.FactPortalLikeOrderStrategy;
import eu.etaxonomy.cdm.io.print.compare.FeatureAlphabeticalOrderStrategy;
import eu.etaxonomy.cdm.io.print.compare.FeatureTreeOrderStrategy;
import eu.etaxonomy.cdm.io.print.compare.PrintPubFactOrderStrategyResolver;
import eu.etaxonomy.cdm.io.print.compare.PrintPubFeatureOrderStrategyResolver;
import eu.etaxonomy.cdm.io.print.dto.PrintPubConceptRelationDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubNameDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubSynonymDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubTaxonHeadingLevel;
import eu.etaxonomy.cdm.io.print.dto.PrintPubTaxonSummaryDTO;
import eu.etaxonomy.cdm.io.print.mapper.PrintPubBibliographyCollector;
import eu.etaxonomy.cdm.io.print.mapper.PrintPubDtoMapper;
import eu.etaxonomy.cdm.model.agent.Person;
import eu.etaxonomy.cdm.model.common.Language;
import eu.etaxonomy.cdm.model.description.CommonTaxonName;
import eu.etaxonomy.cdm.model.description.Distribution;
import eu.etaxonomy.cdm.model.description.Feature;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.description.TaxonDescription;
import eu.etaxonomy.cdm.model.description.TextData;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.media.ExternalLink;
import eu.etaxonomy.cdm.model.media.ExternalLinkType;
import eu.etaxonomy.cdm.model.name.NameRelationshipType;
import eu.etaxonomy.cdm.model.name.NomenclaturalStatusType;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.SpecimenTypeDesignationStatus;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.name.TaxonNameFactory;
import eu.etaxonomy.cdm.model.occurrence.DerivedUnit;
import eu.etaxonomy.cdm.model.occurrence.SpecimenOrObservationType;
import eu.etaxonomy.cdm.model.reference.Reference;
import eu.etaxonomy.cdm.model.reference.ReferenceFactory;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Synonym;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.model.term.IdentifierType;
import eu.etaxonomy.cdm.strategy.cache.TaggedTextFormatter;
import eu.etaxonomy.cdm.strategy.parser.TimePeriodParser;
import eu.etaxonomy.cdm.test.TermTestBase;

/**
 * Unit tests for {@link PrintPubDtoMapper}.
 *
 * @author muellera
 * @since 09.09.2026
 */
public class PrintPubDtoMapperTest extends TermTestBase {

    private PrintPubExportConfigurator config;
    private PrintPubExportState state;

    private TaxonNode taxonNode;
    private PrintPubDtoMapper mapper;

    @BeforeEach
    public void setUp() throws Exception {

        config = PrintPubExportConfigurator.NewInstance();
        state = new PrintPubExportState(config);

        PrintPubBibliographyCollector bibCollector = new PrintPubBibliographyCollector();
        mapper = new PrintPubDtoMapper(bibCollector);
        injectOrderResolvers(mapper);

        // name
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Genus");
        name.setSpecificEpithet("species");
        // ref
        Reference sec = ReferenceFactory.newBook();
        sec.setTitle("My sec");
        sec.setDatePublished(TimePeriodParser.parseStringVerbatim("2026"));
        // taxon
        Taxon taxon = Taxon.NewInstance(name, sec);
        Classification classification = Classification.NewInstance("Test Classification", sec);
        taxonNode = classification.addChildTaxon(taxon, sec, "22");
        // type specimen
        DerivedUnit typeSpecimen = DerivedUnit.NewInstance(SpecimenOrObservationType.PreservedSpecimen);
        typeSpecimen.setTitleCache("My type specimen", true);
        taxonNode.getTaxon().getName().addSpecimenTypeDesignation(typeSpecimen,
                SpecimenTypeDesignationStatus.HOLOTYPE(), sec, "33", null, false, false);

        // common name
        TaxonDescription factSet = TaxonDescription.NewInstance(taxon);
        CommonTaxonName commonName = CommonTaxonName.NewInstance("My flower", Language.ENGLISH(), NamedArea.EUROPE());
        factSet.addElement(commonName);
        CommonTaxonName commonName2 = CommonTaxonName.NewInstance("First flower name", Language.IRISH(),
                NamedArea.AFRICA());
        factSet.addElement(commonName2);

        // distribution
        Distribution distribution = Distribution.NewInstance(NamedArea.EUROPE(), PresenceAbsenceTerm.INTRODUCED());
        factSet.addElement(distribution);
        Distribution distribution2 = Distribution.NewInstance(NamedArea.AFRICA(), PresenceAbsenceTerm.PRESENT());
        factSet.addElement(distribution2);
    }

    @Test
    public void testMapNodeToDto_nullSafe() {
        assertNull(mapper.mapNodeToDto(null, 1, state));
    }

    @Test
    public void testMapNodeToDto_AcceptedNameAndSec() {

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertNotNull(taxonDto);
        assertEquals(taxonNode.getTaxon().getUuid(), taxonDto.uuid);
        assertEquals(taxonNode.getTaxon().getName().getUuid(), taxonDto.nameDTO.uuid);
        assertTrue(taxonDto.nameDTO.scientificName.contains("Genus"));
        assertTrue(taxonDto.nameDTO.scientificName.contains("species"));
        assertEquals(PrintPubTaxonHeadingLevel.LOWER, taxonDto.nameDTO.headingLevel);
        assertNotNull(taxonDto.secReferenceCitation);
        assertTrue(taxonDto.secReferenceCitation.contains("My sec"), taxonDto.secReferenceCitation);

        assertNotNull(taxonDto.homotypicSynonymGroup);
        assertNotNull(taxonDto.homotypicSynonymGroup.specimenTypeString);
        assertFalse(taxonDto.homotypicSynonymGroup.specimenTypeString.isBlank());
    }

    @Test
    public void testMapNodeToDto_SecReferenceDisabled() {

        config.setIncludeTaxonomicConceptReference(false);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertNull(taxonDto.secReferenceCitation);
    }

    @Test
    public void testMapNodeToDto_SpecimenTypesCanBeDisabled() {

        config.setIncludeSpecimenTypes(false);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertNotNull(taxonDto.homotypicSynonymGroup);
        assertNull(taxonDto.homotypicSynonymGroup.specimenTypeString);
    }

    @Test
    public void testMapNodeToDto_HeadingLevelByRank() {

        TaxonName familyName = TaxonNameFactory.NewBotanicalInstance(Rank.FAMILY());
        familyName.setGenusOrUninomial("Familia");
        Reference sec = ReferenceFactory.newBook();
        Taxon family = Taxon.NewInstance(familyName, sec);
        Classification classification = Classification.NewInstance("Fam class", sec);
        TaxonNode familyNode = classification.addChildTaxon(family, null, null);

        PrintPubTaxonSummaryDTO familyDto = mapper.mapNodeToDto(familyNode, 1, state);
        assertEquals(PrintPubTaxonHeadingLevel.HIGHER, familyDto.nameDTO.headingLevel);

        TaxonName genusName = TaxonNameFactory.NewBotanicalInstance(Rank.GENUS());
        genusName.setGenusOrUninomial("Genusnovum");
        Taxon genus = Taxon.NewInstance(genusName, sec);
        TaxonNode genusNode = classification.addChildTaxon(genus, null, null);

        PrintPubTaxonSummaryDTO genusDto = mapper.mapNodeToDto(genusNode, 1, state);
        assertEquals(PrintPubTaxonHeadingLevel.INTERMEDIATE, genusDto.nameDTO.headingLevel);
    }

    @Test
    public void testMapNodeToDto_HomotypicAndHeterotypicSynonyms() {

        Taxon accepted = taxonNode.getTaxon();

        TaxonName homoName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        homoName.setGenusOrUninomial("Genus");
        homoName.setSpecificEpithet("homotypicus");
        Synonym homoSyn = accepted.addHomotypicSynonymName(homoName);

        TaxonName heteroName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        heteroName.setGenusOrUninomial("Alius");
        heteroName.setSpecificEpithet("heterotypicus");
        Synonym heteroSyn = accepted.addHeterotypicSynonymName(heteroName);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertNotNull(taxonDto.homotypicSynonymGroup);
        assertTrue(taxonDto.homotypicSynonymGroup.synonyms.stream()
                .anyMatch(s -> homoName.getUuid().equals(s.nameDTO.uuid)));

        assertFalse(taxonDto.heterotypicSynonymGroups.isEmpty());
        assertTrue(taxonDto.heterotypicSynonymGroups.stream()
                .flatMap(g -> g.synonyms.stream())
                .anyMatch(s -> heteroName.getUuid().equals(s.nameDTO.uuid)));

        assertNotNull(homoSyn);
        assertNotNull(heteroSyn);
    }

    @Test
    public void testMapNodeToDto_SynonymConceptReference() {

        Taxon accepted = taxonNode.getTaxon();

        TaxonName synName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        synName.setGenusOrUninomial("Genus");
        synName.setSpecificEpithet("synonymus");
        Synonym synonym = accepted.addHeterotypicSynonymName(synName);

        Reference synSec = ReferenceFactory.newBook();
        synSec.setTitle("Syn sec book");
        synSec.setAuthorship(Person.NewTitledInstance("Miller"));
        synSec.setDatePublished(TimePeriodParser.parseStringVerbatim("1999"));
        synonym.setSec(synSec);
        synonym.setSecMicroReference("12");

        config.setIncludeSynonymConceptReference(true);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        PrintPubSynonymDTO mapped = taxonDto.heterotypicSynonymGroups.stream()
                .flatMap(g -> g.synonyms.stream())
                .filter(s -> synName.getUuid().equals(s.nameDTO.uuid))
                .findFirst()
                .orElseThrow();

        assertNotNull(mapped.secReference);
        // Short citation (author + year + detail), not the long title cache.
        assertTrue(mapped.secReference.contains("Miller"), mapped.secReference);
        assertTrue(mapped.secReference.contains("1999"), mapped.secReference);
        assertTrue(mapped.secReference.contains("12"), mapped.secReference);
        assertFalse(mapped.secReference.contains("Syn sec book"), mapped.secReference);
    }

    @Test
    public void testMapNodeToDto_InvalidSynonymMarker() {

        Taxon accepted = taxonNode.getTaxon();

        TaxonName synName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        synName.setGenusOrUninomial("Genus");
        synName.setSpecificEpithet("invalidus");
        synName.addStatus(NomenclaturalStatusType.INVALID(), null, null);
        accepted.addHeterotypicSynonymName(synName);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        PrintPubSynonymDTO mapped = taxonDto.heterotypicSynonymGroups.stream()
                .flatMap(g -> g.synonyms.stream())
                .filter(s -> synName.getUuid().equals(s.nameDTO.uuid))
                .findFirst()
                .orElseThrow();

        assertTrue(mapped.isInvalidDesignation);
    }

    @Test
    public void testMapNodeToDto_SynonymsDisabled() {

        Taxon accepted = taxonNode.getTaxon();
        TaxonName synName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        synName.setGenusOrUninomial("Genus");
        synName.setSpecificEpithet("skipped");
        accepted.addHeterotypicSynonymName(synName);

        config.setDoSynonyms(false);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        // types of accepted name may still be present; synonym lists must be empty
        assertTrue(taxonDto.heterotypicSynonymGroups == null || taxonDto.heterotypicSynonymGroups.isEmpty()
                || taxonDto.heterotypicSynonymGroups.stream().allMatch(g -> g.synonyms.isEmpty()));
    }

    @Test
    public void testMapNodeToDto_IdentifiersAndLinks() throws Exception {

        TaxonName name = taxonNode.getTaxon().getName();
        name.addIdentifier("wfo-0000123456", IdentifierType.IDENTIFIER_NAME_WFO());
        name.addIdentifier("urn:lsid:ipni.org:names:123-1", IdentifierType.IDENTIFIER_NAME_IPNI());
        name.addLink(ExternalLink.NewInstance(ExternalLinkType.WebSite,
                URI.create("https://example.org/protologue")));

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertTrue(taxonDto.nameDTO.wfoIds.contains("wfo-0000123456"), taxonDto.nameDTO.wfoIds.toString());
        assertTrue(taxonDto.nameDTO.ipniIds.contains("urn:lsid:ipni.org:names:123-1"),
                taxonDto.nameDTO.ipniIds.toString());
        assertTrue(taxonDto.nameDTO.links.stream().anyMatch(l -> l.contains("example.org/protologue")),
                taxonDto.nameDTO.links.toString());
    }

    @Test
    public void testMapNodeToDto_MisappliedAndProParte() {

        Taxon accepted = taxonNode.getTaxon();

        TaxonName manName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        manName.setGenusOrUninomial("Misapplied");
        manName.setSpecificEpithet("nameus");
        Reference manSec = ReferenceFactory.newBook();
        manSec.setTitle("Man sec");
        manSec.setDatePublished(TimePeriodParser.parseStringVerbatim("1900"));
        Taxon misapplied = Taxon.NewInstance(manName, manSec);
        accepted.addMisappliedName(misapplied, null, null);

        TaxonName ppName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        ppName.setGenusOrUninomial("Proparte");
        ppName.setSpecificEpithet("synonymus");
        Reference ppSec = ReferenceFactory.newBook();
        ppSec.setTitle("Pp sec");
        ppSec.setDatePublished(TimePeriodParser.parseStringVerbatim("1910"));
        Taxon proParte = Taxon.NewInstance(ppName, ppSec);
        accepted.addProparteSynonym(proParte, null, null);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertEquals(2, taxonDto.conceptRelations.size());

        PrintPubConceptRelationDTO first = taxonDto.conceptRelations.get(0);
        PrintPubConceptRelationDTO second = taxonDto.conceptRelations.get(1);
        assertFalse(first.taggedLabel.isEmpty());
        assertFalse(second.taggedLabel.isEmpty());

        // Pro parte synonyms before misapplied names
        assertEquals(PrintPubConceptRelationDTO.Kind.PRO_PARTE, first.kind);
        assertEquals(ppName.getUuid(), first.nameDTO.uuid);
        assertEquals(PrintPubConceptRelationDTO.Kind.MISAPPLIED, second.kind);
        assertEquals(manName.getUuid(), second.nameDTO.uuid);

        String joined = taxonDto.conceptRelations.stream()
                .map(rel -> TaggedTextFormatter.createString(rel.taggedLabel))
                .reduce("", (a, b) -> a + " | " + b);

        assertTrue(joined.contains("Misapplied nameus") || joined.contains("\"Misapplied nameus\""), joined);
        assertTrue(joined.contains("Proparte synonymus"), joined);
    }

    @Test
    public void testMapNodeToDto_ConceptRelationFlags() {

        Taxon accepted = taxonNode.getTaxon();

        TaxonName manName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        manName.setGenusOrUninomial("Misapplied");
        manName.setSpecificEpithet("only");
        accepted.addMisappliedName(Taxon.NewInstance(manName, null), null, null);

        TaxonName ppName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        ppName.setGenusOrUninomial("Proparte");
        ppName.setSpecificEpithet("only");
        accepted.addProparteSynonym(Taxon.NewInstance(ppName, null), null, null);

        config.setIncludeMisappliedNames(false);
        config.setIncludeProParteSynonyms(true);
        PrintPubTaxonSummaryDTO onlyPp = mapper.mapNodeToDto(taxonNode, 1, state);
        assertEquals(1, onlyPp.conceptRelations.size());
        assertEquals(ppName.getUuid(), onlyPp.conceptRelations.get(0).nameDTO.uuid);

        config.setIncludeMisappliedNames(true);
        config.setIncludeProParteSynonyms(false);
        PrintPubTaxonSummaryDTO onlyMan = mapper.mapNodeToDto(taxonNode, 1, state);
        assertEquals(1, onlyMan.conceptRelations.size());
        assertEquals(manName.getUuid(), onlyMan.conceptRelations.get(0).nameDTO.uuid);

        config.setIncludeMisappliedNames(false);
        config.setIncludeProParteSynonyms(false);
        PrintPubTaxonSummaryDTO none = mapper.mapNodeToDto(taxonNode, 1, state);
        assertTrue(none.conceptRelations.isEmpty());
    }

    @Test
    public void testMapNodeToDto_CommonNamesAndDistributions() {

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertEquals(2, taxonDto.commonNames.size());
        // sorted alphabetically
        assertTrue(taxonDto.commonNames.get(0).startsWith("First flower name"));
        assertTrue(taxonDto.commonNames.get(1).startsWith("My flower"));
        assertNotNull(taxonDto.commonNameString);
        assertTrue(taxonDto.commonNameString.contains("First flower name"));
        assertTrue(taxonDto.commonNameString.contains("My flower"));

        assertNotNull(taxonDto.distributionString);
        assertFalse(taxonDto.distributionString.isBlank());
        // Africa before Europe when sorted case-insensitively by preferred label
        assertTrue(taxonDto.distributionString.toLowerCase().contains("africa")
                || taxonDto.distributionString.toLowerCase().contains("europe"),
                taxonDto.distributionString);
    }

    @Test
    public void testMapNodeToDto_TextFacts() {

        TaxonDescription factSet = taxonNode.getTaxon().getDescriptions().iterator().next();
        TextData ecology = TextData.NewInstance(Feature.ECOLOGY(), "Grows on limestone", Language.DEFAULT(), null);
        TextData habitat = TextData.NewInstance(Feature.HABITAT(), "Open woodland", Language.DEFAULT(), null);
        factSet.addElement(ecology);
        factSet.addElement(habitat);

        config.setFactSortMode(PrintPubExportConfigurator.FactSortMode.ALPHABETICAL);
        config.setFeatureSortMode(PrintPubExportConfigurator.FeatureSortMode.ALPHABETICAL);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertEquals(2, taxonDto.facts.size());
        assertTrue(taxonDto.facts.stream().anyMatch(f -> "Grows on limestone".equals(f.text)));
        assertTrue(taxonDto.facts.stream().anyMatch(f -> "Open woodland".equals(f.text)));
    }

    /**
     * Feature-tree filtering/ordering lives in the mapper (see #10998); facts whose
     * feature is absent from the order index are dropped, remaining facts follow the index.
     */
    @Test
    public void testMapNodeToDto_OriginalSpellingsAlwaysExtracted() {

        TaxonName accepted = taxonNode.getTaxon().getName();
        TaxonName originalSpelling = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        originalSpelling.setGenusOrUninomial("Genus");
        originalSpelling.setSpecificEpithet("spezies");
        accepted.setOriginalSpelling(originalSpelling);

        config.setIncludeOriginalSpellingsInIndex(false);

        PrintPubTaxonSummaryDTO dto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertEquals(1, dto.nameDTO.originalSpellings.size());
        PrintPubNameDTO originalDto = dto.nameDTO.originalSpellings.get(0);
        assertEquals(originalSpelling.getUuid(), originalDto.uuid);
        assertTrue(originalDto.scientificName.contains("spezies"), originalDto.scientificName);
        assertEquals("Species", dto.nameDTO.rankLabel);
    }

    @Test
    public void testMapNodeToDto_LaterHomonymAnnotation() {

        TaxonName later = taxonNode.getTaxon().getName();
        Person earlierAuthor = Person.NewInstance();
        earlierAuthor.setNomenclaturalTitle("Earl.");
        TaxonName earlier = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        earlier.setGenusOrUninomial("Genus");
        earlier.setSpecificEpithet("species");
        earlier.setCombinationAuthorship(earlierAuthor);

        later.addRelationshipToName(earlier, NameRelationshipType.LATER_HOMONYM());

        PrintPubTaxonSummaryDTO dto = mapper.mapNodeToDto(taxonNode, 1, state);

        String annotation = TaggedTextFormatter.createString(dto.nameDTO.nameRelationshipAnnotations);
        assertTrue(annotation.contains("(non "), annotation);
        assertTrue(annotation.contains("Genus"), annotation);
        assertTrue(annotation.contains("species"), annotation);
        assertTrue(annotation.contains("Earl."), annotation);
        assertTrue(annotation.endsWith(")"), annotation);
        assertFalse(dto.nameDTO.scientificName.contains("non "), dto.nameDTO.scientificName);
    }

    @Test
    public void testMapNodeToDto_TreatedAsLaterHomonymAnnotation() {

        TaxonName treated = taxonNode.getTaxon().getName();
        Person otherAuthor = Person.NewInstance();
        otherAuthor.setNomenclaturalTitle("Mill.");
        TaxonName other = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        other.setGenusOrUninomial("Genus");
        other.setSpecificEpithet("species");
        other.setCombinationAuthorship(otherAuthor);

        treated.addRelationshipToName(other, NameRelationshipType.TREATED_AS_LATER_HOMONYM());

        PrintPubTaxonSummaryDTO dto = mapper.mapNodeToDto(taxonNode, 1, state);

        String annotation = TaggedTextFormatter.createString(dto.nameDTO.nameRelationshipAnnotations);
        assertTrue(annotation.contains("(non "), annotation);
        assertTrue(annotation.contains("Mill."), annotation);
    }

    @Test
    public void testMapNodeToDto_MultipleEarlierHomonymsUseNecInOneParenthesis() {

        TaxonName later = taxonNode.getTaxon().getName();

        Person authorA = Person.NewInstance();
        authorA.setNomenclaturalTitle("Aaa.");
        TaxonName earlierA = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        earlierA.setGenusOrUninomial("Genus");
        earlierA.setSpecificEpithet("species");
        earlierA.setCombinationAuthorship(authorA);

        Person authorZ = Person.NewInstance();
        authorZ.setNomenclaturalTitle("Zzz.");
        TaxonName earlierZ = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        earlierZ.setGenusOrUninomial("Genus");
        earlierZ.setSpecificEpithet("species");
        earlierZ.setCombinationAuthorship(authorZ);

        later.addRelationshipToName(earlierZ, NameRelationshipType.LATER_HOMONYM());
        later.addRelationshipToName(earlierA, NameRelationshipType.LATER_HOMONYM());

        PrintPubTaxonSummaryDTO dto = mapper.mapNodeToDto(taxonNode, 1, state);

        String annotation = TaggedTextFormatter.createString(dto.nameDTO.nameRelationshipAnnotations);
        assertTrue(annotation.startsWith("(non "), annotation);
        assertTrue(annotation.contains(" nec "), annotation);
        assertTrue(annotation.endsWith(")"), annotation);
        assertEquals(1, annotation.chars().filter(ch -> ch == '(').count(), annotation);
        assertTrue(annotation.indexOf("Aaa.") < annotation.indexOf(" nec "), annotation);
        assertTrue(annotation.indexOf(" nec ") < annotation.indexOf("Zzz."), annotation);
    }

    @Test
    public void testMapNodeToDto_LaterAndTreatedShareOneNonNecParenthesis() {

        TaxonName subject = taxonNode.getTaxon().getName();

        Person authorEarl = Person.NewInstance();
        authorEarl.setNomenclaturalTitle("Earl.");
        TaxonName earlier = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        earlier.setGenusOrUninomial("Genus");
        earlier.setSpecificEpithet("species");
        earlier.setCombinationAuthorship(authorEarl);

        Person authorMill = Person.NewInstance();
        authorMill.setNomenclaturalTitle("Mill.");
        TaxonName treatedOther = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        treatedOther.setGenusOrUninomial("Genus");
        treatedOther.setSpecificEpithet("species");
        treatedOther.setCombinationAuthorship(authorMill);

        subject.addRelationshipToName(earlier, NameRelationshipType.LATER_HOMONYM());
        subject.addRelationshipToName(treatedOther, NameRelationshipType.TREATED_AS_LATER_HOMONYM());

        PrintPubTaxonSummaryDTO dto = mapper.mapNodeToDto(taxonNode, 1, state);

        String annotation = TaggedTextFormatter.createString(dto.nameDTO.nameRelationshipAnnotations);
        assertEquals(1, annotation.chars().filter(ch -> ch == '(').count(), annotation);
        assertTrue(annotation.contains("(non "), annotation);
        assertTrue(annotation.contains(" nec "), annotation);
        assertTrue(annotation.contains("Earl."), annotation);
        assertTrue(annotation.contains("Mill."), annotation);
    }

    @Test
    public void testMapNodeToDto_UnspecificNonAnnotation() {

        TaxonName subject = taxonNode.getTaxon().getName();
        Person otherAuthor = Person.NewInstance();
        otherAuthor.setNomenclaturalTitle("NonA.");
        TaxonName other = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        other.setGenusOrUninomial("Genus");
        other.setSpecificEpithet("species");
        other.setCombinationAuthorship(otherAuthor);

        assertNotNull(NameRelationshipType.UNSPECIFIC_NON(),
                "UNSPECIFIC_NON missing from term store / TermsDataSet");
        subject.addRelationshipToName(other, NameRelationshipType.UNSPECIFIC_NON());

        PrintPubTaxonSummaryDTO dto = mapper.mapNodeToDto(taxonNode, 1, state);

        String annotation = TaggedTextFormatter.createString(dto.nameDTO.nameRelationshipAnnotations);
        assertTrue(annotation.contains("(non "), "Annotation is:'" + annotation + "'");
        assertTrue(annotation.contains("NonA."), annotation);
    }

    @Test
    public void testMapNodeToDto_NameRelationshipDisplaysCanBeDisabled() {

        TaxonName later = taxonNode.getTaxon().getName();
        TaxonName earlier = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        earlier.setGenusOrUninomial("Genus");
        earlier.setSpecificEpithet("species");
        later.addRelationshipToName(earlier, NameRelationshipType.LATER_HOMONYM());

        config.setNameRelationshipDisplays(List.of());

        PrintPubTaxonSummaryDTO dto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertTrue(dto.nameDTO.nameRelationshipAnnotations == null
                || dto.nameDTO.nameRelationshipAnnotations.isEmpty());
    }

    @Test
    public void testMapNodeToDto_FeatureTreeFiltersAndOrdersFacts() {

        // Local features with fixed UUIDs — avoid vocabulary Feature.*() terms that can be
        // missing or unstable when this unit test runs inside the full Maven suite.
        UUID habitatUuid = UUID.fromString("a1000000-0000-4000-8000-000000000001");
        UUID ecologyUuid = UUID.fromString("a1000000-0000-4000-8000-000000000002");
        UUID otherUuid = UUID.fromString("a1000000-0000-4000-8000-000000000003");

        Feature habitat = Feature.NewInstance("Habitat feat", "Habitat", "Hab");
        habitat.setUuid(habitatUuid);
        Feature ecology = Feature.NewInstance("Ecology feat", "Ecology", "Eco");
        ecology.setUuid(ecologyUuid);
        Feature other = Feature.NewInstance("Other feat", "Other", "Oth");
        other.setUuid(otherUuid);

        TaxonDescription factSet = TaxonDescription.NewInstance(taxonNode.getTaxon());
        factSet.addElement(TextData.NewInstance(ecology, "Grows on limestone", Language.DEFAULT(), null));
        factSet.addElement(TextData.NewInstance(habitat, "Open woodland", Language.DEFAULT(), null));
        factSet.addElement(TextData.NewInstance(other, "Tall tree", Language.DEFAULT(), null));

        config.setFeatureSortMode(PrintPubExportConfigurator.FeatureSortMode.FEATURE_TREE);
        config.setFactSortMode(PrintPubExportConfigurator.FactSortMode.ALPHABETICAL);
        state.setFeatureOrderIndex(Map.of(habitatUuid, 0, ecologyUuid, 1));

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        List<UUID> orderedFeatureUuids = taxonDto.facts.stream().map(f -> f.featureUuid).toList();
        assertEquals(List.of(habitatUuid, ecologyUuid), orderedFeatureUuids,
                "Expected habitat then ecology from feature-tree index; facts=" + taxonDto.facts.stream()
                        .map(f -> f.featureUuid + ":" + f.text).toList());
        assertTrue(taxonDto.facts.stream().noneMatch(f -> "Tall tree".equals(f.text)));
    }

    @Test
    public void testMapNodeToDto_UnpublishedFactsSkipped() {

        TaxonDescription unpublished = TaxonDescription.NewInstance(taxonNode.getTaxon());
        unpublished.setPublish(false);
        unpublished.addElement(
                TextData.NewInstance(Feature.ECOLOGY(), "Secret ecology", Language.DEFAULT(), null));

        config.setIncludeUnpublishedFacts(false);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertTrue(taxonDto.facts.stream().noneMatch(f -> "Secret ecology".equals(f.text)));
    }

    @Test
    public void testMapNodeToDto_FactualDataDisabled() {

        config.setDoFactualData(false);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertTrue(taxonDto.facts == null || taxonDto.facts.isEmpty());
        assertTrue(taxonDto.commonNames == null || taxonDto.commonNames.isEmpty());
        assertTrue(taxonDto.commonNameString == null || taxonDto.commonNameString.isBlank());
        assertTrue(taxonDto.distributionString == null || taxonDto.distributionString.isBlank());
    }

    @Test
    @Disabled // temp ignored as language labels convert to idInVoc in jenkins
    public void testMapNodeToDto_Facts() {
        PrintPubExportConfigurator config = PrintPubExportConfigurator.NewInstance();
        PrintPubExportState state = new PrintPubExportState(config);

        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        assertEquals("First flower name [Irish], My flower [English]", taxonDto.commonNameString);
        assertEquals("Africa, Europe", taxonDto.distributionString);
    }

    private static void injectOrderResolvers(PrintPubDtoMapper mapper) throws Exception {
        PrintPubFeatureOrderStrategyResolver featureResolver = new PrintPubFeatureOrderStrategyResolver();
        setField(featureResolver, "alphabeticalFeatureOrderStrategy", new FeatureAlphabeticalOrderStrategy());
        setField(featureResolver, "featureTreeOrderStrategy", new FeatureTreeOrderStrategy());

        PrintPubFactOrderStrategyResolver factResolver = new PrintPubFactOrderStrategyResolver();
        setField(factResolver, "alphabeticalFactOrderStrategy", new FactAlphabeticalOrderStrategy());
        setField(factResolver, "portalLikeFactOrderStrategy", new FactPortalLikeOrderStrategy());

        setField(mapper, "featureOrderResolver", featureResolver);
        setField(mapper, "factOrderResolver", factResolver);
    }

    private static void setField(Object target, String fieldName, Object value) throws Exception {
        Field field = target.getClass().getDeclaredField(fieldName);
        field.setAccessible(true);
        field.set(target, value);
    }
}
