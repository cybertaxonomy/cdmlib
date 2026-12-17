/**
* Copyright (C) 2009 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.persistence.dao.hibernate.taxon;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.FileNotFoundException;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import eu.etaxonomy.cdm.filter.TaxonNodeFilter;
import eu.etaxonomy.cdm.filter.TaxonNodeFilterBuilder;
import eu.etaxonomy.cdm.hibernate.HibernateProxyHelper;
import eu.etaxonomy.cdm.model.common.CdmBase;
import eu.etaxonomy.cdm.model.description.DescriptionBase;
import eu.etaxonomy.cdm.model.description.DescriptionElementBase;
import eu.etaxonomy.cdm.model.description.Distribution;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.description.TaxonDescription;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.NomenclaturalCode;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.reference.Reference;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.persistence.dao.description.IDescriptionDao;
import eu.etaxonomy.cdm.persistence.dao.description.IDescriptionElementDao;
import eu.etaxonomy.cdm.persistence.dao.taxon.IClassificationDao;
import eu.etaxonomy.cdm.persistence.dao.taxon.ITaxonNodeDao;
import eu.etaxonomy.cdm.persistence.dao.taxon.ITaxonNodeFilterDao;
import eu.etaxonomy.cdm.persistence.dao.term.IDefinedTermDao;
import eu.etaxonomy.cdm.test.integration.spring.CdmDataSet;
import eu.etaxonomy.cdm.test.integration.spring.CdmTransactionalSpringIntegrationTest;

/**
 * @author a.mueller
 * @since 2014/06/13
 */
public class TaxonNodeFilterDaoHibernateImplTest extends CdmTransactionalSpringIntegrationTest {

    @Autowired
    private ITaxonNodeDao taxonNodeDao;

    @Autowired
    private IClassificationDao classificationDao;

    @Autowired
    private IDescriptionDao descriptionDao;

    @Autowired
    private IDescriptionElementDao descriptionElementDao;

    @Autowired
    private ITaxonNodeFilterDao filterDao;

    @Autowired
    private IDefinedTermDao termDao;

    private final UUID europeUuid = UUID.fromString("e860871c-3a14-4ef2-9367-bbd92586c95b");
    private final UUID germanyUuid = UUID.fromString("7b7c2db5-aa44-4302-bdec-6556fd74b0b9");
    private final UUID denmarkUuid = UUID.fromString("f818c97e-fd61-42fe-9d75-d433f8cb349c");
    private final UUID franceUuid = UUID.fromString("41c5129a-3465-42cc-b016-59ab9ffad71a");

    private final UUID middleEuropeUuid = UUID.fromString("d292f237-da3d-408b-93a1-3257a8c80b97");
    private final UUID africaUuid = UUID.fromString("9444016a-b334-4772-8795-ed4019552087");

    private final UUID uuidNode1Gen = UUID.fromString("ec88fd49-59c8-4228-a826-77dff951d7f8");
    private final UUID uuidNode2Fam = UUID.fromString("4c0ecc22-e3c0-445d-912a-93ee49fb256a");
    private final UUID uuidNode3Spec = UUID.fromString("30ba17f1-2f37-4286-9665-27d5adbd230d");
    private final UUID uuidNode4SubSpec1 = UUID.fromString("2e6ca5d6-2fc8-4f0c-a3fe-03e596dd8afe");
    private final UUID uuidNode5SubSpec2 = UUID.fromString("e01f56c7-0315-450b-a05b-881d21adf02b");
    private final UUID uuidNodeUnpublished = UUID.fromString("96888466-f40e-43ed-a17d-cdc62bdf0ff0");

    private Classification classification1;
    private TaxonNode node1;
    private TaxonNode node2;
    private TaxonNode node3;
    private TaxonNode node4;
    private TaxonNode node5;
    private TaxonNode nodeUnpublished;
    private Taxon taxon1;
    private Taxon taxon2;
    private Taxon taxon3;
    private Taxon taxon4;
    private Taxon taxon5;
    private Taxon taxonUnpublished;

    @BeforeEach
    public void setUp() throws Exception {

        /*
         * classification 1
         *  - node1 (taxon1, Genus)  -- was Europe in old version, but failed to test propagating area filter to taxa with no distributions
         *   - node3 (taxon3, Species, Germany)  //if subspecies exists in Denmark only this is not fully correct !!
         *    - node4 (taxon4, Subspecies, Denmark, absent)
         *    - node5 (taxon5, Subspecies)
         *  - node2 (taxon2, Family, France)
         */
        classification1 = Classification.NewInstance("TestClassification");
        Reference citation = null;
        String microCitation = null;
        taxon1 = Taxon.NewInstance(TaxonName.NewInstance(NomenclaturalCode.ICNAFP, Rank.GENUS(), "Genus", null, null, null, null, null, null, null), null);
        taxon2 = Taxon.NewInstance(TaxonName.NewInstance(NomenclaturalCode.ICNAFP, Rank.FAMILY(), "Myfamily", null, null, null, null, null, null, null), null);
        taxon3 = Taxon.NewInstance(TaxonName.NewInstance(NomenclaturalCode.ICNAFP, Rank.SPECIES(), "Genus", null, "species", null, null, null, null, null), null);
        taxon4 = Taxon.NewInstance(TaxonName.NewInstance(NomenclaturalCode.ICNAFP, Rank.SUBSPECIES(), "Genus", null, "species", "first", null, null, null, null), null);
        taxon5 = Taxon.NewInstance(TaxonName.NewInstance(NomenclaturalCode.ICNAFP, Rank.SUBSPECIES(), "Genus", null, "species", "before-first", null, null, null, null), null);
        taxonUnpublished = Taxon.NewInstance(TaxonName.NewInstance(NomenclaturalCode.ICNAFP, Rank.SUBSPECIES(), "Genus", null, "species", "unpub", null, null, null, null), null);
        taxonUnpublished.setPublish(false);

        NamedArea europe = (NamedArea) termDao.load(europeUuid);
        NamedArea germany = (NamedArea) termDao.load(germanyUuid);
        NamedArea denmark = (NamedArea) termDao.load(denmarkUuid);
        NamedArea france = (NamedArea) termDao.load(franceUuid);
        save(TaxonDescription.NewInstance(taxon2)).addElement(save(Distribution.NewInstance(france, PresenceAbsenceTerm.NATIVE())));
        save(TaxonDescription.NewInstance(taxon3)).addElement(save(Distribution.NewInstance(germany, PresenceAbsenceTerm.NATIVE())));
        save(TaxonDescription.NewInstance(taxon4)).addElement(save(Distribution.NewInstance(denmark, PresenceAbsenceTerm.ABSENT())));

        node1 = classification1.addChildTaxon(taxon1, citation, microCitation);
        node1.setUuid(uuidNode1Gen);
        node1= taxonNodeDao.save(node1);

        node2 = classification1.addChildTaxon(taxon2, citation, microCitation);
        node2.setUuid(uuidNode2Fam);
        node2 = taxonNodeDao.save(node2);

        node3 = node1.addChildTaxon(taxon3, citation, microCitation);
        node3.setUuid(uuidNode3Spec);
        taxonNodeDao.save(node3);

        node4 = node3.addChildTaxon(taxon4, citation, microCitation);
        node4.setUuid(uuidNode4SubSpec1);
        taxonNodeDao.save(node4);

        node5 = node3.addChildTaxon(taxon5, citation, microCitation);
        node5.setUuid(uuidNode5SubSpec2);
        node5 = taxonNodeDao.save(node5);

        nodeUnpublished = node3.addChildTaxon(taxonUnpublished, citation, microCitation);
        nodeUnpublished.setUuid(uuidNodeUnpublished);
        nodeUnpublished = taxonNodeDao.save(nodeUnpublished);

        //MergeResult result = taxonNodeDao.merge(node5, true);
        //node5 = (TaxonNode) result.getMergedEntity();

        //taxonNodeDao.save(node5);

        classificationDao.save(classification1);
    }

    @Test
    public void testListUuidsOrdered() {
        Classification classification = classificationDao.findByUuid(classification1.getUuid());

        List<UUID> listUuid;

        //UUID
        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder().orClassification(classification);
        builder = builder.sortMode(TaxonNodeFilter.TaxonNodeFilterSortMode.TREEINDEX);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        List<UUID> expectedList = Arrays.asList(new UUID[]{uuidNode1Gen, uuidNode3Spec, uuidNode4SubSpec1, uuidNode5SubSpec2, uuidNode2Fam});
        //in theory node1 and 3 as well as node4 and 5 could be exchanged depending on the id they get. But we expect
        //in this test environment that node1.id < node2.id and node4.id < node5.id
        assertEquals(expectedList, listUuid);

        List<Integer> idList = filterDao.listIds(builder.build());
        assertEquals((Integer)node1.getId(), idList.get(0));
        assertEquals((Integer)node3.getId(), idList.get(1));
        assertEquals((Integer)node4.getId(), idList.get(2));
        assertEquals((Integer)node5.getId(), idList.get(3));
        assertEquals((Integer)node2.getId(), idList.get(4));

        //ID
        builder.sortMode(TaxonNodeFilter.TaxonNodeFilterSortMode.ID);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        expectedList = Arrays.asList(new UUID[]{uuidNode1Gen, uuidNode2Fam, uuidNode3Spec, uuidNode4SubSpec1, uuidNode5SubSpec2});
        //in theory the given id is not necessarily ascending per save, but usually it is, at least in test environment
        //and therefore we expect the given result
        assertEquals(expectedList, listUuid);

        builder.sortMode(TaxonNodeFilter.TaxonNodeFilterSortMode.TREEINDEX_DESC);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        expectedList = Arrays.asList(new UUID[]{uuidNode2Fam, uuidNode5SubSpec2, uuidNode4SubSpec1, uuidNode3Spec, uuidNode1Gen});
        //in theory node 1 and 3 as well as node 4 and 5 could be exchanged depending on the id they get. But we expect
        //in this test environment that node1.id < node2.id and node4.id < node5.id
        assertEquals(expectedList, listUuid);

        idList = filterDao.listIds(builder.build());
        assertEquals((Integer)node2.getId(), idList.get(0));
        assertEquals((Integer)node5.getId(), idList.get(1));
        assertEquals((Integer)node4.getId(), idList.get(2));
        assertEquals((Integer)node3.getId(), idList.get(3));
        assertEquals((Integer)node1.getId(), idList.get(4));
    }

    @Test
    public void testListUuidsOrderedByNameAndRank() {
        Classification classification = classificationDao.findByUuid(classification1.getUuid());

        //Sort by rank and name
        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder()
                .orClassification(classification)
                .sortMode(TaxonNodeFilter.TaxonNodeFilterSortMode.ALPHABETIC_WITH_RANK);

        //UUID List
        List<UUID> listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        //family should be sorted before genus and children due to rank
        //subspecies 2 should be sorted before subspecies 1 due to alphabetic order
        List<UUID> expectedList = Arrays.asList(new UUID[]{uuidNode2Fam, uuidNode1Gen, uuidNode3Spec,
                uuidNode5SubSpec2, uuidNode4SubSpec1});
        assertEquals(expectedList, listUuid);

        //ID list
        List<Integer> idList = filterDao.listIds(builder.build());
        int i = 0;
        assertEquals((Integer)node2.getId(), idList.get(i++));
        assertEquals((Integer)node1.getId(), idList.get(i++));
        assertEquals((Integer)node3.getId(), idList.get(i++));
        assertEquals((Integer)node5.getId(), idList.get(i++));
        assertEquals((Integer)node4.getId(), idList.get(i++));

        //Sort by name only
        builder.sortMode(TaxonNodeFilter.TaxonNodeFilterSortMode.ALPHABETIC);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        //genus and children should be sorted before family (due to alphabet only)
        //subspecies 2 should be sorted before subspecies 1 (due to alphabetic order)
        expectedList = Arrays.asList(new UUID[]{uuidNode1Gen, uuidNode3Spec, uuidNode5SubSpec2, uuidNode4SubSpec1, uuidNode2Fam});
        assertEquals(expectedList, listUuid);
    }

    @Test
    public void testListUuidsByAreas() {

        String message = "wrong number of nodes filtered";
//        System.out.println("start:" + new DateTime().toString());

        NamedArea europe = CdmBase.deproxy(termDao.load(europeUuid), NamedArea.class);
        NamedArea middleEurope = CdmBase.deproxy(termDao.load(middleEuropeUuid), NamedArea.class);
        NamedArea africa = CdmBase.deproxy(termDao.load(africaUuid), NamedArea.class);
        NamedArea germany = CdmBase.deproxy(termDao.load(germanyUuid), NamedArea.class);
        NamedArea denmark = CdmBase.deproxy(termDao.load(denmarkUuid), NamedArea.class);

        List<UUID> listUuid;

        //europe
        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder().orArea(europe);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(2, listUuid.size(), message);
        assertTrue(listUuid.contains(node2.getUuid()));
        assertTrue(listUuid.contains(node3.getUuid()));
        assertFalse(listUuid.contains(node4.getUuid())); //status is absent

        //germany
        builder = TaxonNodeFilter.builder()
                .orArea(germany)
                .propagateDistributionToHigherTaxa(false);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), message);
        assertTrue(listUuid.contains(node3.getUuid())); //German taxon but no propagation to parent
        //...propagate
        builder = TaxonNodeFilter.builder()
                .orArea(germany)
                .propagateDistributionToHigherTaxa(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(2, listUuid.size(), message);
        assertTrue(listUuid.contains(node3.getUuid())); //German taxon and ...
        assertTrue(listUuid.contains(node1.getUuid())); //propagated parent
        builder = TaxonNodeFilter.builder()
                .orArea(germany)
                .propagateDistributionToHigherTaxa(true);
        assertEquals(2, filterDao.count(builder.build()));

        //middleEurope
        builder = TaxonNodeFilter.builder()
                .orArea(middleEurope)
                .propagateDistributionToHigherTaxa(false);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), message);
        assertTrue(listUuid.contains(node3.getUuid()));
        //... propagate
        builder = TaxonNodeFilter.builder()
                .orArea(middleEurope)
                .propagateDistributionToHigherTaxa(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(2, listUuid.size(), message);
        assertTrue(listUuid.contains(node3.getUuid()));  //German taxon and ...
        assertTrue(listUuid.contains(node1.getUuid()));  //propagated parent

        //denmark - find all propagated parents
        builder = TaxonNodeFilter.builder()
                .orArea(denmark)
                .includeAbsentDistributions(true)          //subspecies has absent distribution in denmark
                .propagateDistributionToHigherTaxa(true);  //note: does not really make sense for absent distributions
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(3, listUuid.size(), message);
        assertTrue(listUuid.contains(node4.getUuid()));
        assertTrue(listUuid.contains(node3.getUuid()));  //propagated parent
        assertTrue(listUuid.contains(node1.getUuid()));  //propagated parent

        //find subspecies in denmark and propagate to parent,
        //but not to grand parent as it is not in the taxonomic scope (subtree filter)
        builder = TaxonNodeFilter.builder()
                .orArea(denmark)
                .propagateDistributionToHigherTaxa(true)
                .includeAbsentDistributions(true)    //note: does not really make sense for absent distributions
                .orSubtree(node3);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(2, listUuid.size(), message);
        assertTrue(listUuid.contains(node4.getUuid()));
        assertTrue(listUuid.contains(node3.getUuid()));  //propagated parent
        assertFalse(listUuid.contains(node1.getUuid()));  //should not be included due to subtree filter
        builder = TaxonNodeFilter.builder()
                .orArea(denmark)
                .propagateDistributionToHigherTaxa(true)
                .includeAbsentDistributions(true)    //note: does not really make sense for absent distributions
                .orSubtree(node3);
        assertEquals(2, filterDao.count(builder.build()));

        //africa - no available distribution
        builder = TaxonNodeFilter.builder()
                .orArea(africa);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(0, listUuid.size(), message);
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = "/eu/etaxonomy/cdm/database/ClearDBDataSet.xml")
    public void testListUuidsByRank() {
        String message = "wrong number of nodes filtered";
        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder();
        List<UUID> listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), message);  //test start condition without rank filter

        builder = TaxonNodeFilter.builder()
                .rankMin(Rank.SPECIES())
                .rankMax(Rank.GENUS());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(2, listUuid.size(), message);
        assertTrue(listUuid.contains(node1.getUuid()));
        assertTrue(listUuid.contains(node3.getUuid()));

        builder = TaxonNodeFilter.builder()
                .rankMin(Rank.SPECIES())
                .rankMax(Rank.KINGDOM());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(3, listUuid.size(), message);
        assertTrue(listUuid.contains(node1.getUuid()));
        assertTrue(listUuid.contains(node2.getUuid()));
        assertTrue(listUuid.contains(node3.getUuid()));

        builder = TaxonNodeFilter.builder()
                .rankMin(Rank.FAMILY())
                .rankMax(Rank.FAMILY());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), message);
        assertTrue(listUuid.contains(node2.getUuid()));

        builder = TaxonNodeFilter.builder()
                .rankMin(Rank.VARIETY())
                .rankMax(Rank.SPECIES());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(3, listUuid.size(), message);
        assertTrue(listUuid.contains(node3.getUuid()));
        assertTrue(listUuid.contains(node4.getUuid()));
        assertTrue(listUuid.contains(node5.getUuid()));

        builder = TaxonNodeFilter.builder()
                .rankMin(Rank.KINGDOM())
                .rankMax(Rank.ORDER());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(0, listUuid.size(), message);

        //reset
        Rank nullRank = null;
        builder.rankMax(nullRank)
               .rankMin(nullRank);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "Reseting the rank filters should work");

        builder = TaxonNodeFilter.builder()
                .rankMin(Rank.KINGDOM())
                .rankMax(Rank.ORDER());
        UUID nullUuid = null;
        builder.rankMax(nullUuid)
               .rankMin(nullUuid);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "Reseting the rank filters should work");
    }

    @Test
    public void testListUuidsBySubtree() {
        Classification classification = classificationDao.findByUuid(classification1.getUuid());
        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder()
                .orSubtree(node1);
        List<UUID> listUuid = filterDao.listUuids(builder.build());
//      List<TaxonNode> children = taxonNodeDao.listChildrenOf(node1, null, null, null, true);
        assertEquals(4, listUuid.size(), "All 4 children should be returned");
        assertTrue(listUuid.contains(node4.getUuid()));
        assertFalse(listUuid.contains(node2.getUuid()));
        assertFalse(listUuid.contains(classification.getRootNode().getUuid()));

        builder = TaxonNodeFilter.builder().orSubtree(classification.getRootNode());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        builder.includeRootNodes(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(6, listUuid.size(), "All 6 children including root node should be returned");

        builder = TaxonNodeFilter.builder().orSubtree(node3);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(3, listUuid.size(), "All 3 children should be returned");

        builder.orSubtree(node2);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(4, listUuid.size(), "All 3 children and node 2 should be returned");
        assertTrue(listUuid.contains(node2.getUuid()));

        builder = TaxonNodeFilter.builder()
                .orSubtree(node1)
                .notSubtree(node4);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(3, listUuid.size(), "Node and 2 children but not node4 should be returned");
        assertFalse(listUuid.contains(node4.getUuid()));

        //uuids
        builder = TaxonNodeFilter.builder().orSubtree(node3.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(3, listUuid.size(), "All 3 children should be returned");

        builder = TaxonNodeFilter.builder().orSubtree(taxon1.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(0, listUuid.size(), "A NON subtree uuid should not return a result");

    }

    @Test
    public void testIncludeUnpublished(){

        Classification classification = classificationDao.findByUuid(classification1.getUuid());

        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder()
                .orSubtree(classification.getRootNode());
        List<UUID> listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        builder.includeUnpublished(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(6, listUuid.size(), "All 6 children including unpublished should be returned");

        builder = builder.includeRootNodes(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(7, listUuid.size(), "All 7 children including root node should be returned");
    }

    @Test
    public void testListUuidsByClassification() {

        Classification classification = classificationDao.findByUuid(classification1.getUuid());

        List<UUID> listUuid;

        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder().orClassification(classification);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(5, listUuid.size(), "All 5 children but not root node should be returned");

        builder.includeRootNodes(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(6, listUuid.size(), "All 6 children including root node should be returned");

        builder = TaxonNodeFilter.builder()
                .orClassification(classification.getUuid())
                .includeRootNodes(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(6, listUuid.size(), "All 6 children should be returned");

        builder = TaxonNodeFilter.builder().orClassification(taxon1.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(0, listUuid.size(), "A NON classification uuid should not return a result");
    }

    @Test
    public void testListUuidsByTaxon() {

        List<UUID> listUuid;

        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder().orTaxon(taxon1);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), "The 1 taxon should be returned");

        builder = TaxonNodeFilter.builder().orTaxon(taxon1.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), "The 1 taxon should be returned");

        builder = TaxonNodeFilter.builder()
                .orTaxon(taxon1.getUuid())
                .orTaxon(taxon2.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(2, listUuid.size(), "The 2 taxa should be returned");

        builder = TaxonNodeFilter.builder().orTaxon(node1.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(0, listUuid.size(), "A NON taxon uuid should not return a result");
    }

    @Test
    public void testListUuidsByTaxonNode() {

        TaxonNodeFilter filter;
        List<UUID> listUuid;

        filter = TaxonNodeFilter.builder().orTaxonNode(node1).build();
        listUuid = filterDao.listUuids(filter);
        assertEquals(1, listUuid.size(), "The 1 taxon should be returned");

        filter = TaxonNodeFilter.builder().orTaxonNode(node1.getUuid()).build();
        listUuid = filterDao.listUuids(filter);
        assertEquals(1, listUuid.size(), "The 1 nodes should be returned");

        filter = TaxonNodeFilter.builder().orTaxonNode(node1.getUuid()).orTaxonNode(node2.getUuid()).build();
        listUuid = filterDao.listUuids(filter);
        assertEquals(2, listUuid.size(), "The 2 nodes should be returned");

        filter = TaxonNodeFilter.builder().orTaxonNode(taxon1.getUuid()).build();
        listUuid = filterDao.listUuids(filter);
        assertEquals(0, listUuid.size(), "A NON taxon node uuid should not return a result");

    }

    @Test
    public void testListUuidsCombined() {

        Classification classification = classificationDao.findByUuid(classification1.getUuid());

        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder().orSubtree(node1);
        List<UUID> listUuid = filterDao.listUuids(builder.build());
        assertEquals(4, listUuid.size(), "All 4 children should be returned");

        builder.orClassification(classification.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(4, listUuid.size(), "Still 4 children should be returned");

        builder.orTaxon(taxon3).orTaxon(taxon4);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(2, listUuid.size(), "The 2 children should be returned");

        builder.orTaxonNode(node3.getUuid());
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), "1 node should remain");

        //New
        builder = TaxonNodeFilter.builder().orSubtree(node1)
                .orClassification(classification.getUuid())  //4 children, see above
                .rankMax(Rank.uuidSpecies);

        listUuid = filterDao.listUuids(builder.build());
        assertEquals(3, listUuid.size(), "3 children should be returned");

        builder.rankMin(Rank.uuidSpecies);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), "Only species should be returned");

        Rank nullRank = null;
        builder.rankMin(nullRank)
               .includeUnpublished(true);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(4, listUuid.size(), "4 children should be returned, including unpublished");

        NamedArea germany = HibernateProxyHelper.deproxy(termDao.load(germanyUuid), NamedArea.class);
        builder.orArea(germany);
        listUuid = filterDao.listUuids(builder.build());
        assertEquals(1, listUuid.size(), "1 child should be returned");
    }

    @Test
    public void testCountBySubtree() {

        Classification classification = classificationDao.findByUuid(classification1.getUuid());

        TaxonNodeFilterBuilder builder = TaxonNodeFilter.builder().orSubtree(node1);
        long n = filterDao.count(builder.build());
        assertEquals(4, n, "All 4 children should be returned");

        builder = TaxonNodeFilter.builder().orSubtree(classification.getRootNode());
        n = filterDao.count(builder.build());
        assertEquals(5, n, "All 5 children but not root node should be returned");

        builder.includeRootNodes(true);
        n = filterDao.count(builder.build());
        assertEquals(6, n, "All 6 children including root node should be returned");
    }

    private <S extends DescriptionBase<?>> S save(S newDescription) {
        descriptionDao.save(newDescription);
        return newDescription;
    }

    private <T extends DescriptionElementBase> T save(T newInstance) {
        descriptionElementDao.save(newInstance);
        return newInstance;
    }

    @Override
    public void createTestDataSet() throws FileNotFoundException {}

}
