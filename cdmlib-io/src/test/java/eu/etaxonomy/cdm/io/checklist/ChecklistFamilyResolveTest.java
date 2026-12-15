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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.name.TaxonNameFactory;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.test.TermTestBase;

/**
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistFamilyResolveTest extends TermTestBase {

    @Test
    public void testStreamingFamilyTracker() {
        Classification classification = Classification.NewInstance("Test");

        TaxonNode orderNode = addTaxon(classification, null, Rank.ORDER(), "Asterales");
        TaxonNode familyNode = addTaxon(classification, orderNode, Rank.FAMILY(), "Asteraceae");
        TaxonNode genusNode = addTaxon(classification, familyNode, Rank.GENUS(), "Aster");
        TaxonNode speciesNode = addTaxon(classification, genusNode, Rank.SPECIES(), "Aster", "alpinus");
        TaxonNode nextFamily = addTaxon(classification, orderNode, Rank.FAMILY(), "Campanulaceae");
        TaxonNode nextGenus = addTaxon(classification, nextFamily, Rank.GENUS(), "Campanula");

        ChecklistExportState state = new ChecklistExportState(ChecklistExportConfigurator.NewInstance());

        assertNull(state.resolveFamily(orderNode));
        assertEquals("Asteraceae", state.resolveFamily(familyNode));
        assertEquals("Asteraceae", state.resolveFamily(genusNode));
        assertEquals("Asteraceae", state.resolveFamily(speciesNode));
        assertEquals("Campanulaceae", state.resolveFamily(nextFamily));
        assertEquals("Campanulaceae", state.resolveFamily(nextGenus));
    }

    @Test
    public void testAncestorFallbackWhenFamilyNotInStream() {
        Classification classification = Classification.NewInstance("Test");
        TaxonNode familyNode = addTaxon(classification, null, Rank.FAMILY(), "Rosaceae");
        TaxonNode genusNode = addTaxon(classification, familyNode, Rank.GENUS(), "Rosa");

        ChecklistExportState state = new ChecklistExportState(ChecklistExportConfigurator.NewInstance());
        // Only the genus is visited; family must still be resolved via ancestor walk.
        assertEquals("Rosaceae", state.resolveFamily(genusNode));
    }

    @Test
    public void testFamilyColumnActive() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        assertTrue(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.FAMILY));
        int withFamily = ChecklistColumn.activeColumns(config).size();

        config.setIncludeFamily(false);
        assertEquals(withFamily - 1, ChecklistColumn.activeColumns(config).size());
    }

    private static TaxonNode addTaxon(Classification classification, TaxonNode parent, Rank rank,
            String uninomial) {
        return addTaxon(classification, parent, rank, uninomial, null);
    }

    private static TaxonNode addTaxon(Classification classification, TaxonNode parent, Rank rank,
            String uninomial, String specificEpithet) {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(rank);
        name.setGenusOrUninomial(uninomial);
        if (specificEpithet != null) {
            name.setSpecificEpithet(specificEpithet);
        }
        Taxon taxon = Taxon.NewInstance(name, null);
        if (parent == null) {
            return classification.addChildTaxon(taxon, null, null);
        }
        return parent.addChildTaxon(taxon, null, null);
    }
}
