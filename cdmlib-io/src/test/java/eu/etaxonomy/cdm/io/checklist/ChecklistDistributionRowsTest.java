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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import eu.etaxonomy.cdm.model.description.DescriptionType;
import eu.etaxonomy.cdm.model.description.Distribution;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.description.TaxonDescription;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.name.TaxonNameFactory;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.test.TermTestBase;

/**
 * @author muellera
 * @since 15.12.2026
 */
public class ChecklistDistributionRowsTest extends TermTestBase {

    private final ChecklistRowFactory factory = new ChecklistRowFactory();

    @Test
    public void testAggregateHighestStatusPerArea() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);

        NamedArea europe = NamedArea.EUROPE();
        NamedArea africa = NamedArea.AFRICA();

        TaxonDescription description = TaxonDescription.NewInstance(taxon);
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.ABSENT()));
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.PRESENT()));
        description.addElement(Distribution.NewInstance(africa, PresenceAbsenceTerm.INTRODUCED()));

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeDistributions(true);

        List<ChecklistRow> rows = factory.createDistributionRows(taxon, config);
        assertEquals(2, rows.size());

        ChecklistRow africaRow = rows.stream()
                .filter(r -> africa.getLabel().equals(r.getArea()))
                .findFirst().orElseThrow();
        assertEquals(taxon.getUuid(), africaRow.getTaxonUuid());
        assertTrue(africaRow.getFullName().contains("Aster"));
        assertEquals(PresenceAbsenceTerm.INTRODUCED().getLabel(), africaRow.getDistributionStatus());

        ChecklistRow europeRow = rows.stream()
                .filter(r -> europe.getLabel().equals(r.getArea()))
                .findFirst().orElseThrow();
        // PRESENT must win over ABSENT (presence preferred / higher order)
        assertEquals(PresenceAbsenceTerm.PRESENT().getLabel(), europeRow.getDistributionStatus());
    }

    @Test
    public void testComputedDistributionsOptional() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);

        NamedArea europe = NamedArea.EUROPE();
        TaxonDescription computed = TaxonDescription.NewInstance(taxon);
        computed.setTypes(java.util.EnumSet.of(
                DescriptionType.AGGREGATED_DISTRIBUTION));
        computed.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.NATIVE()));

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeDistributions(true);
        assertEquals(1, factory.createDistributionRows(taxon, config).size());

        config.setIncludeComputedDistributions(false);
        assertEquals(0, factory.createDistributionRows(taxon, config).size());
    }

    @Test
    public void testFilteredAreaStatusColumn() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);

        NamedArea europe = NamedArea.EUROPE();
        NamedArea africa = NamedArea.AFRICA();
        TaxonDescription description = TaxonDescription.NewInstance(taxon);
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.ABSENT()));
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.PRESENT()));
        description.addElement(Distribution.NewInstance(africa, PresenceAbsenceTerm.INTRODUCED()));

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.getTaxonNodeFilter().orArea(europe);
        config.setFilteredAreaLabel(europe.getLabel());
        config.setIncludeFilteredAreaStatus(true);

        assertTrue(config.isIncludeFilteredAreaStatus());
        assertTrue(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.FILTERED_AREA_STATUS));
        assertEquals("Status (" + europe.getLabel() + ")", config.getFilteredAreaStatusHeader());

        Classification classification = Classification.NewInstance("Test");
        TaxonNode node = classification.addChildTaxon(taxon, null, null);
        ChecklistRow row = factory.createAcceptedRow(node, config);
        assertEquals(PresenceAbsenceTerm.PRESENT().getLabel(), row.getFilteredAreaStatus());
    }

    @Test
    public void testDistributionColumnsAndConfig() {
        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        assertTrue(!config.needsDistributionTable());

        config.setIncludeDistributions(true);
        assertTrue(config.needsDistributionTable());
        assertTrue(config.hasMultipleTables());

        List<ChecklistColumn> columns = ChecklistColumn.activeColumns(config, ChecklistTable.DISTRIBUTIONS);
        assertEquals(4, columns.size());
        assertEquals(ChecklistColumn.TAXON_UUID, columns.get(0));
        assertEquals(ChecklistColumn.FULL_NAME, columns.get(1));
        assertEquals(ChecklistColumn.AREA, columns.get(2));
        assertEquals(ChecklistColumn.DISTRIBUTION_STATUS, columns.get(3));
    }

    @Test
    public void testUnpublishedDistributionsOptional() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);

        NamedArea europe = NamedArea.EUROPE();
        TaxonDescription unpublished = TaxonDescription.NewInstance(taxon);
        unpublished.setPublish(false);
        unpublished.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.NATIVE()));

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeDistributions(true);
        assertEquals(0, factory.createDistributionRows(taxon, config).size());

        config.setIncludeUnpublishedDistributions(true);
        assertEquals(1, factory.createDistributionRows(taxon, config).size());
    }

    @Test
    public void testUnpublishedColumn() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);
        taxon.setPublish(false);

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.getTaxonNodeFilter().setIncludeUnpublished(true);
        config.setIncludeUnpublished(true);
        assertTrue(ChecklistColumn.activeColumns(config).contains(ChecklistColumn.UNPUBLISHED));

        Classification classification = Classification.NewInstance("Test");
        TaxonNode node = classification.addChildTaxon(taxon, null, null);
        ChecklistRow row = factory.createAcceptedRow(node, config);
        assertEquals(Boolean.TRUE, row.getUnpublished());
        assertEquals("1", ChecklistColumn.UNPUBLISHED.valueOf(row));
    }

    @Test
    public void testExactGeoAreaFilterForDistributions() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);

        NamedArea europe = NamedArea.EUROPE();
        NamedArea africa = NamedArea.AFRICA();
        TaxonDescription description = TaxonDescription.NewInstance(taxon);
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.PRESENT()));
        description.addElement(Distribution.NewInstance(africa, PresenceAbsenceTerm.INTRODUCED()));

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeDistributions(true);
        config.getTaxonNodeFilter().orArea(europe);
        config.setDistributionAreaFilterMode(ChecklistDistributionAreaFilterMode.EXACT_GEO_AREA);
        config.setAllowedDistributionAreaUuids(java.util.Collections.singleton(europe.getUuid()));

        List<ChecklistRow> rows = factory.createDistributionRows(taxon, config);
        assertEquals(1, rows.size());
        assertEquals(europe.getLabel(), rows.get(0).getArea());
    }

    @Test
    public void testNoAreaFilterModeAllowsAllAreas() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);

        NamedArea europe = NamedArea.EUROPE();
        NamedArea africa = NamedArea.AFRICA();
        TaxonDescription description = TaxonDescription.NewInstance(taxon);
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.PRESENT()));
        description.addElement(Distribution.NewInstance(africa, PresenceAbsenceTerm.INTRODUCED()));

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeDistributions(true);
        config.getTaxonNodeFilter().orArea(europe);
        config.setDistributionAreaFilterMode(ChecklistDistributionAreaFilterMode.NONE);
        config.setAllowedDistributionAreaUuids(null);

        assertEquals(2, factory.createDistributionRows(taxon, config).size());
    }

    @Test
    public void testAreaHasSubareasInTree() {
        NamedArea parent = NamedArea.NewInstance("Parent", "Parent", "PAR");
        NamedArea child = NamedArea.NewInstance("Child", "Child", "CHD");
        eu.etaxonomy.cdm.model.term.TermTree<NamedArea> tree =
                eu.etaxonomy.cdm.model.term.TermTree.NewInstance(eu.etaxonomy.cdm.model.term.TermType.NamedArea);
        eu.etaxonomy.cdm.model.term.TermNode<NamedArea> parentNode = tree.getRoot().addChild(parent);
        parentNode.addChild(child);

        assertTrue(ChecklistClassificationExport.areaHasSubareasInTree(tree, parent.getUuid()));
        assertTrue(!ChecklistClassificationExport.areaHasSubareasInTree(tree, child.getUuid()));
        assertTrue(!ChecklistClassificationExport.areaHasSubareasInTree(tree, NamedArea.EUROPE().getUuid()));
    }

    @Test
    public void testAreaAndStatusTreeFilters() {
        TaxonName name = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        name.setGenusOrUninomial("Aster");
        name.setSpecificEpithet("alpinus");
        Taxon taxon = Taxon.NewInstance(name, null);

        NamedArea europe = NamedArea.EUROPE();
        NamedArea africa = NamedArea.AFRICA();
        TaxonDescription description = TaxonDescription.NewInstance(taxon);
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.PRESENT()));
        description.addElement(Distribution.NewInstance(europe, PresenceAbsenceTerm.ABSENT()));
        description.addElement(Distribution.NewInstance(africa, PresenceAbsenceTerm.INTRODUCED()));

        ChecklistExportConfigurator config = ChecklistExportConfigurator.NewInstance();
        config.setIncludeDistributions(true);

        Set<UUID> onlyEurope = new HashSet<>(Collections.singleton(europe.getUuid()));
        config.setAllowedDistributionAreaUuids(onlyEurope);
        List<ChecklistRow> areaFiltered = factory.createDistributionRows(taxon, config);
        assertEquals(1, areaFiltered.size());
        assertEquals(europe.getLabel(), areaFiltered.get(0).getArea());
        assertEquals(PresenceAbsenceTerm.PRESENT().getLabel(), areaFiltered.get(0).getDistributionStatus());

        config.setAllowedDistributionAreaUuids(null);
        Set<UUID> onlyAbsent = new HashSet<>(Collections.singleton(PresenceAbsenceTerm.ABSENT().getUuid()));
        config.setAllowedDistributionStatusUuids(onlyAbsent);
        List<ChecklistRow> statusFiltered = factory.createDistributionRows(taxon, config);
        assertEquals(1, statusFiltered.size());
        assertEquals(europe.getLabel(), statusFiltered.get(0).getArea());
        assertEquals(PresenceAbsenceTerm.ABSENT().getLabel(), statusFiltered.get(0).getDistributionStatus());
    }
}
