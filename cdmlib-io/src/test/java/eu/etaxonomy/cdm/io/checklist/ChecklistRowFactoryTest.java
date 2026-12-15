/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.model.common.Language;
import eu.etaxonomy.cdm.model.name.NomenclaturalStatusType;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.name.TaxonNameFactory;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.SynonymType;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.model.taxon.TaxonNodeStatus;
import eu.etaxonomy.cdm.model.taxon.TaxonStatus;
import eu.etaxonomy.cdm.test.TermTestBase;

/**
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistRowFactoryTest extends TermTestBase {

    private final ChecklistRowFactory factory = new ChecklistRowFactory();

    @Test
    public void testAcceptedRowMinimumAndOptionalFields() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Genus");
        name.setSpecificEpithet("species");
        name.setBinomHybrid(true);
        name.addStatus(NomenclaturalStatusType.ILLEGITIMATE(), null, null);

        Taxon taxon = Taxon.NewInstance(name, null);
        taxon.setTaxonStatus(TaxonStatus.PROVISIONALLY_ACCEPTED);

        Classification classification = Classification.NewInstance("Test");
        TaxonNode node = classification.addChildTaxon(taxon, null, null);
        node.setStatus(TaxonNodeStatus.DOUBTFUL);
        node.putPlacementNote(Language.DEFAULT(), "placement note");

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeNameCache(true);
        config.setIncludeAuthorship(true);
        config.setIncludePlacementStatus(true);
        config.setIncludeHybridInfo(true);
        config.setIncludeNomenclaturalStatus(true);

        ChecklistRow row = factory.createAcceptedRow(node, config);

        assertNotNull(row);
        assertEquals(taxon.getUuid(), row.getTaxonUuid());
        assertEquals(ChecklistRecordType.ACCEPTED, row.getRecordType());
        assertNotNull(row.getFullName());
        assertTrue(row.getFullName().contains("Genus"));
        assertEquals(name.getNameCache(), row.getNameCache());
        assertEquals(TaxonStatus.PROVISIONALLY_ACCEPTED.getLabel(), row.getTaxonStatus());
        assertEquals(TaxonNodeStatus.DOUBTFUL.getLabel(), row.getPlacementStatus());
        assertEquals("placement note", row.getPlacementStatusComment());
        assertEquals("1", bool(row.getHybrid()));
        assertEquals("1", bool(row.getHybridName()));
        assertTrue(row.getNomenclaturalStatus().toLowerCase().contains("illeg"));
    }

    @Test
    public void testSynonymAndMisappliedRows() {
        TaxonName acceptedName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        acceptedName.setGenusOrUninomial("Genus");
        acceptedName.setSpecificEpithet("accepta");
        Taxon accepted = Taxon.NewInstance(acceptedName, null);

        TaxonName synName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        synName.setGenusOrUninomial("Genus");
        synName.setSpecificEpithet("synonyma");
        accepted.addSynonymName(synName, SynonymType.HETEROTYPIC_SYNONYM_OF);

        TaxonName misName = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        misName.setGenusOrUninomial("Genus");
        misName.setSpecificEpithet("misappl");
        Taxon misapplied = Taxon.NewInstance(misName, null);
        accepted.addMisappliedName(misapplied, null, null);

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setDoSynonyms(true);
        config.setIncludeMisappliedNames(true);
        config.setIncludeAcceptedTaxonName(true);

        List<ChecklistRow> synonyms = factory.createSynonymRows(accepted, config);
        assertEquals(1, synonyms.size());
        assertEquals(ChecklistRecordType.SYNONYM, synonyms.get(0).getRecordType());
        assertEquals(accepted.getUuid(), synonyms.get(0).getAcceptedTaxonUuid());
        assertEquals(accepted.getName().getTitleCache(), synonyms.get(0).getAcceptedTaxonName());

        List<ChecklistRow> related = factory.createRelatedNameRows(accepted, config);
        assertEquals(1, related.size());
        assertEquals(ChecklistRecordType.MISAPPLIED_NAME, related.get(0).getRecordType());
        assertEquals(accepted.getUuid(), related.get(0).getAcceptedTaxonUuid());
        assertEquals(accepted.getName().getTitleCache(), related.get(0).getAcceptedTaxonName());
    }

    private static String bool(Boolean value) {
        return value != null && value.booleanValue() ? "1" : "0";
    }
}
