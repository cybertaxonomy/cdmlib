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
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.io.print.dto.PrintPubConceptRelationDTO;
import eu.etaxonomy.cdm.io.print.dto.PrintPubTaxonSummaryDTO;
import eu.etaxonomy.cdm.io.print.mapper.PrintPubBibliographyCollector;
import eu.etaxonomy.cdm.io.print.mapper.PrintPubDtoMapper;
import eu.etaxonomy.cdm.model.common.Language;
import eu.etaxonomy.cdm.model.description.CommonTaxonName;
import eu.etaxonomy.cdm.model.description.Distribution;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.description.TaxonDescription;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.SpecimenTypeDesignationStatus;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.name.TaxonNameFactory;
import eu.etaxonomy.cdm.model.occurrence.DerivedUnit;
import eu.etaxonomy.cdm.model.occurrence.SpecimenOrObservationType;
import eu.etaxonomy.cdm.model.reference.Reference;
import eu.etaxonomy.cdm.model.reference.ReferenceFactory;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.strategy.cache.TaggedTextFormatter;
import eu.etaxonomy.cdm.strategy.parser.TimePeriodParser;
import eu.etaxonomy.cdm.test.TermTestBase;

/**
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

        //name
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Genus");
        name.setSpecificEpithet("species");
        //ref
        Reference sec = ReferenceFactory.newBook();
        sec.setTitle("My sec");
        sec.setDatePublished(TimePeriodParser.parseStringVerbatim("2026"));
        //taxon
        Taxon taxon = Taxon.NewInstance(name, sec);
        Classification classification = Classification.NewInstance("Test Classification", sec);
        taxonNode = classification.addChildTaxon(taxon, sec, "22");
        //type specimen
        DerivedUnit typeSpecimen = DerivedUnit.NewInstance(SpecimenOrObservationType.PreservedSpecimen);
        typeSpecimen.setTitleCache("My type specimen", true);
        taxonNode.getTaxon().getName()
            .addSpecimenTypeDesignation(typeSpecimen, SpecimenTypeDesignationStatus.HOLOTYPE(),
                    sec, "33", null, false, false);

        //common name
        TaxonDescription factSet = TaxonDescription.NewInstance(taxon);
        CommonTaxonName commonName = CommonTaxonName.NewInstance("My flower", Language.ENGLISH(), NamedArea.EUROPE());
        factSet.addElement(commonName);
        CommonTaxonName commonName2 = CommonTaxonName.NewInstance("First flower name", Language.IRISH(), NamedArea.AFRICA());
        factSet.addElement(commonName2);

        //distribution
        Distribution distribution = Distribution.NewInstance(NamedArea.EUROPE(), PresenceAbsenceTerm.INTRODUCED());
        factSet.addElement(distribution);
        Distribution distribution2 = Distribution.NewInstance(NamedArea.AFRICA(), PresenceAbsenceTerm.PRESENT());
        factSet.addElement(distribution2);

    }

    @Test
    public void testMapNodeToDto() {

        //map
        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        //types
        assertTrue(taxonDto.homotypicSynonymGroup != null);
        assertTrue(taxonDto.homotypicSynonymGroup.typeSpecimenString != null);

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

        String joined = taxonDto.conceptRelations.stream()
                .map(rel -> TaggedTextFormatter.createString(rel.taggedLabel))
                .reduce("", (a, b) -> a + " | " + b);

        assertTrue(joined.contains("Misapplied nameus") || joined.contains("\"Misapplied nameus\""), joined);
        assertTrue(joined.contains("Proparte synonymus"), joined);
        assertTrue(taxonDto.conceptRelations.stream().anyMatch(r -> r.nameDTO.uuid.equals(manName.getUuid())));
        assertTrue(taxonDto.conceptRelations.stream().anyMatch(r -> r.nameDTO.uuid.equals(ppName.getUuid())));
    }

    @Test
    @Disabled   //temp ignored as language labels convert to idInVoc in jenkins
    public void testMapNodeToDto_Facts() {
        PrintPubExportConfigurator config = PrintPubExportConfigurator.NewInstance();
        PrintPubExportState state = new PrintPubExportState(config);

        //map
        PrintPubTaxonSummaryDTO taxonDto = mapper.mapNodeToDto(taxonNode, 1, state);

        //facts
        assertEquals("First flower name [Irish], My flower [English]", taxonDto.commonNameString);

        //TODO preliminary
        assertEquals("Africa, Europe", taxonDto.distributionString);
    }
}