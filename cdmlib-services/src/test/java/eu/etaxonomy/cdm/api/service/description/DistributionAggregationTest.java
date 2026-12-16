/**
* Copyright (C) 2013 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.api.service.description;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.FileNotFoundException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import eu.etaxonomy.cdm.api.application.ICdmApplication;
import eu.etaxonomy.cdm.api.service.DeleteResult;
import eu.etaxonomy.cdm.api.service.IClassificationService;
import eu.etaxonomy.cdm.api.service.IDescriptionElementService;
import eu.etaxonomy.cdm.api.service.ITaxonService;
import eu.etaxonomy.cdm.api.service.ITermCollectionService;
import eu.etaxonomy.cdm.api.service.ITermService;
import eu.etaxonomy.cdm.common.CdmUtils;
import eu.etaxonomy.cdm.common.JvmLimitsException;
import eu.etaxonomy.cdm.common.monitor.DefaultProgressMonitor;
import eu.etaxonomy.cdm.common.monitor.IProgressMonitor;
import eu.etaxonomy.cdm.filter.TaxonNodeFilter;
import eu.etaxonomy.cdm.model.common.CdmBase;
import eu.etaxonomy.cdm.model.description.DescriptionElementBase;
import eu.etaxonomy.cdm.model.description.DescriptionElementSource;
import eu.etaxonomy.cdm.model.description.DescriptionType;
import eu.etaxonomy.cdm.model.description.Distribution;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.description.TaxonDescription;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.IBotanicalName;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonNameFactory;
import eu.etaxonomy.cdm.model.reference.ICdmTarget;
import eu.etaxonomy.cdm.model.reference.OriginalSourceType;
import eu.etaxonomy.cdm.model.reference.Reference;
import eu.etaxonomy.cdm.model.reference.ReferenceFactory;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.model.term.OrderedTermVocabulary;
import eu.etaxonomy.cdm.model.term.TermTree;
import eu.etaxonomy.cdm.model.term.TermType;
import eu.etaxonomy.cdm.persistence.dao.description.IDescriptionDao;
import eu.etaxonomy.cdm.persistence.dao.reference.IReferenceDao;
import eu.etaxonomy.cdm.test.integration.spring.CdmDataSet;
import eu.etaxonomy.cdm.test.integration.spring.CdmServicesTransactionalSpringIntegrationTest;

/**
 * @author a.kohlbecker
 * @author a.mueller
 * @since Feb 26, 2013
 */
public class DistributionAggregationTest extends CdmServicesTransactionalSpringIntegrationTest {

    private static final Logger logger = LogManager.getLogger();

    private static final UUID T_LAPSANA_UUID = UUID.fromString("f65d47bd-4f49-4ab1-bc4a-bc4551eaa1a8");

    private static final UUID T_LAPSANA_COMMUNIS_UUID = UUID.fromString("2a5ceebb-4830-4524-b330-78461bf8cb6b");

    private static final UUID T_LAPSANA_COMMUNIS_COMMUNIS_UUID = UUID.fromString("441a3c40-0c84-11de-8c30-0800200c9a66");

    private static final UUID T_LAPSANA_COMMUNIS_ADENOPHORA_UUID = UUID.fromString("e4acf200-63b6-11dd-ad8b-0800200c9a66");

    private static final UUID T_LAPSANA_COMMUNIS_ALPINA_UUID = UUID.fromString("596b1325-be50-4b0a-9aa2-3ecd610215f2");

    private static final UUID CLASSIFICATION_UUID = UUID.fromString("4b266053-a841-4980-b548-3f21d8d7d712");

    @Autowired
    private ICdmApplication repository;

    @Autowired
    private ITermService termService;

    @Autowired
    private ITermCollectionService termCollectionService;

    @Autowired
    private IDescriptionElementService descriptionElementService;

    @Autowired
    private IDescriptionDao descriptionDao;

    @Autowired
    private ITaxonService taxonService;

    @Autowired
    private IClassificationService classificationService;

    @Autowired
    private IReferenceDao referenceDao;

    private DistributionAggregation engine;

    // --- Distributions --- //
    // tdwg3 level YUG :  Yugoslavia
    // contains tdwg4 level areas :
    //   YUG-BH	Bosnia-Herzegovina
    //   YUG-CR	Croatia
    //   YUG-KO	Kosovo
    //   YUG-MA	Macedonia
    //   YUG-MN	Montenegro
    private NamedArea yug;
    private NamedArea yug_bh;
    private NamedArea yug_cr;
    private NamedArea yug_ko;
    private NamedArea yug_ma;
    private NamedArea yug_mn;

    private List<UUID> superAreas;
    private Rank upperRank;
    private Rank lowerRank;

    private Reference book_a;
    private Reference book_b;

    private UUID statusOrderTreeUuid;

    private IProgressMonitor monitor;

    @BeforeEach
    public void setUp() {

        superAreas = Arrays.asList(new UUID[]{
        		termService.getAreaByTdwgAbbreviation("YUG").getUuid()
        });
        lowerRank = Rank.SUBSPECIES();
        upperRank = Rank.GENUS();

        yug = termService.getAreaByTdwgAbbreviation("YUG");
        yug_bh = termService.getAreaByTdwgAbbreviation("YUG-BH");
        yug_cr = termService.getAreaByTdwgAbbreviation("YUG-CR");
        yug_ko = termService.getAreaByTdwgAbbreviation("YUG-KO");
        yug_ma = termService.getAreaByTdwgAbbreviation("YUG-MA");
        yug_mn = termService.getAreaByTdwgAbbreviation("YUG-MN");

        book_a = ReferenceFactory.newBook();
        book_a.setTitle("book_a");
        book_b = ReferenceFactory.newBook();
        book_b.setTitle("book_a");
        referenceDao.save(book_a, book_b);

        engine = new DistributionAggregation();
        engine.setBatchMinFreeHeap(35 * 1024 * 1024);
        makeStatusOrder();

        monitor = DefaultProgressMonitor.NewInstance();
    }

    private void makeStatusOrder() {
        if (statusOrderTreeUuid == null){

            TermTree<PresenceAbsenceTerm> statusOrderTree = TermTree.NewInstance(TermType.PresenceAbsenceTerm);

            @SuppressWarnings("unchecked")
            OrderedTermVocabulary<PresenceAbsenceTerm> voc = CdmBase.deproxy(termService.find(PresenceAbsenceTerm.uuidNative).getVocabulary(), OrderedTermVocabulary.class);
            for (PresenceAbsenceTerm term : voc.getTerms()){
                statusOrderTree.getRoot().addChild(term);
            }
            this.termCollectionService.save(voc);

            statusOrderTreeUuid = statusOrderTree.getUuid();
        }
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void test_ignore(){
        PresenceAbsenceTerm endemic = PresenceAbsenceTerm.ENDEMIC_FOR_THE_RELEVANT_AREA();
        addDistributions(
                T_LAPSANA_COMMUNIS_ALPINA_UUID,
                Arrays.asList(new Distribution[] {
                        // should succeed during area aggregation be ignored by rank aggregation
                        // => yug will get status ENDEMIC_FOR_THE_RELEVANT_AREA
                        //    but only for LAPSANA_COMMUNIS_ALPINA
                        Distribution.NewInstance(yug_mn, PresenceAbsenceTerm.ENDEMIC_FOR_THE_RELEVANT_AREA()),
                        // should be ignored by area aggregation
                        // => LAPSANA_COMMUNIS will wave distribution with yug_ko and INTRODUCED_FORMERLY_INTRODUCED
                        Distribution.NewInstance(yug_ko, PresenceAbsenceTerm.INTRODUCED_DOUBTFULLY_INTRODUCED()),
               })
            );

        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byWithinTaxonAndToParent(), superAreas, builder.build(), monitor);
        commitAndStartNewTransaction();
        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        Taxon lapsana_communis_alpina  = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_ALPINA_UUID);
        assertEquals(2, lapsana_communis_alpina.getDescriptions().size());
        assertEquals(1, lapsana_communis_alpina.getDescriptions().stream()
            .filter(td->td.isAggregatedDistribution()).count(), "LCA must have 1 computed description");
        assertEquals(1, lapsana_communis_alpina.getDescriptions().stream()
                .filter(td->td.isAggregatedDistribution())
                .flatMap(td->td.getElements().stream())
                .filter(deb->deb.isInstanceOf(Distribution.class))
                .map(deb->((Distribution)deb))
                .filter(db->db.getStatus().equals(endemic)&&db.getArea().equals(yug)).count(), "Endemic in yug is missing");

        //TODO decide if absent status should aggregate along rank, originally they were not ignored
//        Taxon lapsana_communis  = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);
//        assertEquals(1, lapsana_communis.getDescriptions().size());
//        TaxonDescription description = lapsana_communis.getDescriptions().iterator().next();
//        assertEquals(1, description.getElements().size());
//        int numExpectedFound = 0;
//        for (DescriptionElementBase element : description.getElements()){
//            Distribution distribution = (Distribution)element;
//            if(distribution.getArea().equals(yug_ko)){
//                numExpectedFound++;
//                assertEquals(PresenceAbsenceTerm.INTRODUCED_FORMERLY_INTRODUCED(), distribution.getStatus(), "aggregated status of area YUG-KO wrong");
//            }
//        }
//        assertEquals(numExpectedFound, 1, "YUG-KO should have been found before");
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void testArea_area() {

        Set<Distribution> distributions_LCA = new HashSet<>();

        distributions_LCA.add(newDistribution(book_a, yug_mn, PresenceAbsenceTerm.CULTIVATED(), "1"));
        distributions_LCA.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "2")); // NATIVE should succeed
        distributions_LCA.add(newDistribution(book_a, yug_bh, PresenceAbsenceTerm.INTRODUCED(), "3"));
        distributions_LCA.add(newDistribution(book_a, yug_ma, PresenceAbsenceTerm.NATIVE(), "4")); // NATIVE should succeed
        addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, distributions_LCA);

        Taxon lapsana_communis_alpina  = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_ALPINA_UUID);
        assertEquals(1, lapsana_communis_alpina.getDescriptions().size());

        Set<UUID> classificationUuids = new HashSet<>();
        classificationUuids.add(CLASSIFICATION_UUID);
        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .orClassifications(classificationUuids)
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byWithinTaxon(), superAreas, builder.build(), statusOrderTreeUuid, monitor);
        commitAndStartNewTransaction();

        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        lapsana_communis_alpina  = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_ALPINA_UUID);
        assertEquals(2, lapsana_communis_alpina.getDescriptions().size());

        Distribution accumulatedDistribution = null;
        for (TaxonDescription description : lapsana_communis_alpina.getDescriptions()) {
            if(description.isAggregatedDistribution()) {
                assertNull(accumulatedDistribution, "only one computed Distribution should exists");
                assertEquals(1, description.getElements().size(), "the computed Decsription should have only one element");
                accumulatedDistribution = (Distribution) description.getElements().iterator().next();
                assertEquals(yug, accumulatedDistribution.getArea(), "Expecting area to be YUG");
                assertEquals(PresenceAbsenceTerm.NATIVE(), accumulatedDistribution.getStatus(), "Expecting status to be NATIVE");
            }
        }
        assertNotNull(accumulatedDistribution, "The area YUG should have been found");
        assertEquals(2, accumulatedDistribution.getSources().size(), "Expecting two source references");
        Iterator<DescriptionElementSource> sourceIt = accumulatedDistribution.getSources().iterator();
        // should contain source_LCA_yug_ma and source_LCA_yug_ko, testing the microreference which is unique in the tests
        assertTrue(" 2  4 ".contains(" " + sourceIt.next().getCitationMicroReference() + " "));
        assertTrue(" 2  4 ".contains(" " + sourceIt.next().getCitationMicroReference() + " "));
    }

    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void testArea_rank_and_area_1() {

        //Lapsana communis alpina
        List<Distribution> distributions_LCA = new ArrayList<>();
        distributions_LCA.add(newDistribution(book_a, yug_mn, PresenceAbsenceTerm.CULTIVATED(), "1"));
        distributions_LCA.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "2")); // NATIVE should succeed
        addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, distributions_LCA);

        //Lapsana communis
        List<Distribution> distributions_LC = new ArrayList<>();
        distributions_LC.add(newDistribution(book_a, yug_mn, PresenceAbsenceTerm.CULTIVATED(), "3"));
        distributions_LC.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "4")); // NATIVE should succeed
        addDistributions(T_LAPSANA_COMMUNIS_UUID, distributions_LC);

        //configure aggregation
        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byWithinTaxonAndToParent(), superAreas, builder.build(), monitor);
        config.setToParentSourceMode(AggregationSourceMode.ALL_SAMEVALUE);

        commitAndStartNewTransaction();
        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        //test
        Taxon lapsana_communis  = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);
        assertEquals(2, lapsana_communis.getDescriptions().size(), "Lapsana communis alpina must have 2 Descriptions, 1 with original data, 1 with aggregated data");

        Taxon lapsana = (Taxon) taxonService.load(T_LAPSANA_UUID);
        assertEquals(1, lapsana.getDescriptions().size(), "Lapsana must have 1 Description with only aggregated data (original data does not exist)");
        TaxonDescription lapsanaAggregatedDescription = lapsana.getDescriptions().iterator().next();
        assertTrue(lapsanaAggregatedDescription.isAggregatedDistribution());
        assertEquals(3, lapsanaAggregatedDescription.getElements().size());

        int numExpectedFound = 0; //to test that each "if" part is entered below
        UUID lapsanaDescriptionUuid = lapsanaAggregatedDescription.getUuid();
        UUID yugDistributionUuid = null;
        UUID yug_mn_DistributionUuid = null;

        for (DescriptionElementBase element : lapsanaAggregatedDescription.getElements()){
            Distribution lapsanaDistribution = (Distribution)element;
            if(lapsanaDistribution.getArea().equals(yug)){
                numExpectedFound++;
                assertEquals(PresenceAbsenceTerm.NATIVE(), lapsanaDistribution.getStatus(), "Aggregated status of area YUG is wrong");
                assertEquals(2, lapsanaDistribution.getSources().size());
                // should contain source_LCA_yug_ma and source_LCA_yug_ko, testing the microreference which is unique in the tests
                assertTrue(sourceExists(lapsanaDistribution.getSources(), book_a, "2"));
                assertTrue(sourceExists(lapsanaDistribution.getSources(), book_a, "4"));
                yugDistributionUuid = lapsanaDistribution.getUuid(); //for later
            }
            if(lapsanaDistribution.getArea().equals(yug_mn)){
                numExpectedFound++;
                assertEquals(PresenceAbsenceTerm.CULTIVATED(), lapsanaDistribution.getStatus(), "Aggregated status of area YUG-MN is wrong");
                assertEquals(2, lapsanaDistribution.getSources().size());
                // should contain source_LCA_yug_ma and source_LCA_yug_ko, testing the microreference which is unique in the tests
                assertTrue(sourceExists(lapsanaDistribution.getSources(), book_a, "1"));
                assertTrue(sourceExists(lapsanaDistribution.getSources(), book_a, "3"));
                yug_mn_DistributionUuid = lapsanaDistribution.getUuid();  //for reaggregation test
            }
            if(lapsanaDistribution.getArea().equals(yug_ko)){
                numExpectedFound++;
                assertEquals(PresenceAbsenceTerm.NATIVE(), lapsanaDistribution.getStatus(), "aggregated status of area YUG-KO wrong");
                assertEquals(2, lapsanaDistribution.getSources().size());
                // should contain source_LCA_yug_ma and source_LCA_yug_ko, testing the microreference which is unique in the tests
                assertTrue(sourceExists(lapsanaDistribution.getSources(), book_a, "2"));
                assertTrue(sourceExists(lapsanaDistribution.getSources(), book_a, "4"));
            }
        }
        assertEquals(numExpectedFound, 3, "All three expected areas should have been found before");

        //RERUN aggregation, result should be same except for the little changes,
        //      descriptions, distributions and sources should be reused where possible
        //      (equal instances existed in previous aggregation)

        //add higher status to L. communis alpina/yug_mn
        Set<Distribution> mn_distr = new HashSet<>();
        Distribution distrNative = newDistribution(null, yug_mn, PresenceAbsenceTerm.INTRODUCED(), "5");
        mn_distr.add(distrNative);
        addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, mn_distr);

        Set<DescriptionElementSource> lca_yug_ko_sources = descriptionElementService.load(distributions_LCA.get(1).getUuid(), null).getSources();
        assertEquals(1, lca_yug_ko_sources.size());
        DescriptionElementSource lca_yug_ko_source = lca_yug_ko_sources.iterator().next();
        lca_yug_ko_source.setCitationMicroReference("2a");

        //remove L communis/yug_ko ;
        Distribution lc_yug_ko_distr = distributions_LC.get(1);
        removeDistributions(T_LAPSANA_COMMUNIS_UUID, lc_yug_ko_distr);

        config.setMonitor(DefaultProgressMonitor.NewInstance());
        commitAndStartNewTransaction();
        result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        //test
        lapsana_communis  = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);
        assertEquals(2, lapsana_communis.getDescriptions().size(), "Lapsana communis alpina must still have 2 Descriptions");

        lapsana = (Taxon) taxonService.load(T_LAPSANA_UUID);
        assertEquals(1, lapsana.getDescriptions().size(), "Lapsana must only have 1 Description");
        lapsanaAggregatedDescription = lapsana.getDescriptions().iterator().next();
        assertEquals(lapsanaDescriptionUuid, lapsanaAggregatedDescription.getUuid());
        assertTrue(lapsanaAggregatedDescription.isAggregatedDistribution());
        assertEquals(3, lapsanaAggregatedDescription.getElements().size(), "After reaggregation there should still be only 3 distributions");
        numExpectedFound = 0;
        for (DescriptionElementBase element : lapsanaAggregatedDescription.getElements()){
            Distribution lapsanaDistr = (Distribution)element;
            if(lapsanaDistr.getArea().equals(yug)){
                numExpectedFound++;
                assertEquals(yugDistributionUuid, lapsanaDistr.getUuid());
                assertEquals(PresenceAbsenceTerm.NATIVE(), lapsanaDistr.getStatus(), "aggregated status of area YUG is wrong");
                assertEquals(1, lapsanaDistr.getSources().size());
                assertFalse(sourceExists(lapsanaDistr.getSources(), book_a, "2"));
                assertFalse(sourceExists(lapsanaDistr.getSources(), book_a, "4"));
                assertTrue(sourceExists(lapsanaDistr.getSources(), book_a, "2a"));
            }
            if(lapsanaDistr.getArea().equals(yug_mn)){
                //new status and source after reaggregation
                numExpectedFound++;
                //this may change in future
                assertEquals(yug_mn_DistributionUuid, lapsanaDistr.getUuid(), "Distribution should be reused even if status changes");
                assertEquals(PresenceAbsenceTerm.INTRODUCED(), lapsanaDistr.getStatus(), "aggregated status of area YUG-MN is wrong");
                assertEquals(1, lapsanaDistr.getSources().size(), "on higher status there should only 1 source left");
                assertTrue(sourceExists(lapsanaDistr.getSources(), null, "5"));
            }
            if(lapsanaDistr.getArea().equals(yug_ko)){
                numExpectedFound++;
                assertEquals(PresenceAbsenceTerm.NATIVE(), lapsanaDistr.getStatus(), "aggregated status of area YUG-KO wrong");
                assertEquals(1, lapsanaDistr.getSources().size());
                assertTrue(sourceExists(lapsanaDistr.getSources(), book_a, "2a"));
            }
        }
        assertEquals(numExpectedFound, 3, "All three expected areas should have been found before");
    }

    private boolean sourceExists(Set<DescriptionElementSource> sources, Reference ref, String microCitation) {
        for (DescriptionElementSource source:sources){
            if (CdmUtils.nullSafeEqual(source.getCitation(), ref) &&
                    CdmUtils.nullSafeEqual(source.getCitationMicroReference(), microCitation)){
                return true;
            }
        }
        return false;
    }

    private boolean sourceExists(Set<DescriptionElementSource> sources, ICdmTarget target) {
        for (DescriptionElementSource source:sources){
            if (CdmUtils.nullSafeEqual(source.getCdmSource(), target) &&
                    CdmUtils.nullSafeEqual(source.getType(), OriginalSourceType.Aggregation)){
                return true;
            }
        }
        return false;
    }

    /**
     * Variant of {@link #testArea_rank_and_area_1()} with alternate source references to check the
     * suppression of duplicates.
     *
     * This test relies on {@link #testArea_rank_and_area_1()}
     * an makes assertions only on the alternative source references
     * @throws JvmLimitsException
     */
    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void testArea_rank_and_area_2() throws JvmLimitsException {

        Set<Distribution> distributions_LCA = new HashSet<Distribution>();
        distributions_LCA.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "1"));
        distributions_LCA.add(newDistribution(book_b, yug_ko, PresenceAbsenceTerm.NATIVE(), "2"));

        addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, distributions_LCA);

        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byWithinTaxonAndToParent(), superAreas, builder.build(), monitor);
        config.setToParentSourceMode(AggregationSourceMode.ALL_SAMEVALUE);
        commitAndStartNewTransaction();
        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        Taxon lapsana_communis = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);
        int computedDescriptionsCnt = 0;
        for(TaxonDescription description : lapsana_communis.getDescriptions()) {
            if(description.isAggregatedDistribution()) {
                computedDescriptionsCnt++;
                assertEquals(2, description.getElements().size()); // yug, yug_ko
                for(DescriptionElementBase distribution : description.getElements()) {
                    logger.debug(((Distribution)distribution).getArea() + " " + sourcesToString(distribution));
                    if(((Distribution)distribution).getArea().equals(yug_ko)){
                        assertEquals(2, distribution.getSources().size());
                    }
                    if(((Distribution)distribution).getArea().equals(yug)){
                        assertEquals(2, distribution.getSources().size());
                    }
                }
            }
        }
        assertEquals(1, computedDescriptionsCnt);
    }

    /**
     * Variant of {@link #testArea_rank_and_area_1()} with alternate source references to check the
     * suppression of duplicates.
     *
     * This test relies on {@link #testArea_rank_and_area_1()}
     * an makes assertions only on the alternative source references
     */
    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void testArea_rank_and_area_3() {

        Set<Distribution> distributions_LCA = new HashSet<>();
        distributions_LCA.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "1"));
        distributions_LCA.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "3"));

        addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, distributions_LCA);

        Set<Distribution> distributions_LC = new HashSet<>();
        distributions_LC.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "1"));
        distributions_LC.add(newDistribution(book_b, yug_ko, PresenceAbsenceTerm.NATIVE(), "2"));

        addDistributions(T_LAPSANA_COMMUNIS_UUID, distributions_LC);

        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byWithinTaxonAndToParent(), superAreas, builder.build(), monitor);
        config.setToParentSourceMode(AggregationSourceMode.ALL_SAMEVALUE);
        commitAndStartNewTransaction();
        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        Taxon lapsana_communis = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);
        int computedDescriptionsCnt = 0;
        for(TaxonDescription description : lapsana_communis.getDescriptions()) {
            if(description.isAggregatedDistribution()) {
                computedDescriptionsCnt++;
                assertEquals(2, description.getElements().size());
                for(DescriptionElementBase distribution : description.getElements()) {
                    logger.debug(((Distribution)distribution).getArea() + " " + sourcesToString(distribution));
                    if(((Distribution)distribution).getArea().equals(yug_ko)){
                        assertEquals(2, distribution.getSources().size());
                    }
                    if(((Distribution)distribution).getArea().equals(yug)){
                        assertEquals(3, distribution.getSources().size());
                    }
                }
            }
        }
        assertEquals(1, computedDescriptionsCnt);
    }

    /**
     * Variant of {@link #testArea_rank_and_area_1()} with alternate source references to
     * check the handling of the case where the target taxon already has the distribution which is the
     * result of the aggregation (see https://dev.e-taxonomy.eu/redmine/issues/4366#comment:12)
     *
     * This test relies on {@link #testArea_rank_and_area_1()}
     * and makes assertions only on the alternative source references
     */
    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void testArea_rank_and_area_4() {

        Set<Distribution> distributions_LCA = new HashSet<>();
        distributions_LCA.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "1"));
        addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, distributions_LCA);

        Set<Distribution> distributions_LC = new HashSet<>();
        distributions_LC.add(newDistribution(book_a, yug, PresenceAbsenceTerm.NATIVE(), "2")); //  should succeed
        addDistributions(T_LAPSANA_COMMUNIS_UUID, distributions_LC);

        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byWithinTaxonAndToParent(), superAreas, builder.build(), monitor);
        config.setToParentSourceMode(AggregationSourceMode.DESCRIPTION);  //this is default anyway
        commitAndStartNewTransaction();
        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        Taxon lapsana_communis = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);

        assertEquals(1, lapsana_communis.getDescriptions().stream().filter(d->d.isAggregatedDistribution()).count());
        TaxonDescription lc_description = lapsana_communis.getDescriptions().stream().filter(d->d.isAggregatedDistribution()).findFirst().get();
        assertEquals(2, lc_description.getElements().size());

        Distribution dist_yu_ko = lc_description.getElements().stream()
                .map(el->(Distribution)el).filter(d->d.getArea().equals(yug_ko)).findFirst().get();
        assertEquals(1, dist_yu_ko.getSources().size());
        DescriptionElementSource source = dist_yu_ko.getSources().iterator().next();
        assertNotNull(source.getCdmSource(), "");
        //TODO more checks

        Distribution dist_yu = lc_description.getElements().stream()
                .map(el->(Distribution)el).filter(d->d.getArea().equals(yug)).findFirst().get();
        assertEquals(1, dist_yu.getSources().size());
        source = dist_yu.getSources().iterator().next();
        assertNotNull(source.getCdmSource(), "");
        //TODO more checks
    }

    /**
     * Test to check if {@link AggregationSourceMode#DESCRIPTION} works for toParentAggregation.
     */
    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void test_rank_descriptionMode(){

        Set<Distribution> distributions_LCA = new HashSet<>();
        distributions_LCA.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "1"));

        TaxonDescription descLCA = addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, distributions_LCA);

        Set<Distribution> distributions_LCAD = new HashSet<>();
        distributions_LCAD.add(newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "2"));

        TaxonDescription descLCAD = addDistributions(T_LAPSANA_COMMUNIS_ADENOPHORA_UUID, distributions_LCAD);

        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byToParent(), superAreas, builder.build(), monitor);
        config.setToParentSourceMode(AggregationSourceMode.DESCRIPTION);
        commitAndStartNewTransaction();
        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        Taxon lapsana_communis = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);
        assertEquals(1, lapsana_communis.getDescriptions().size());
        TaxonDescription description = lapsana_communis.getDescriptions().iterator().next();
        assertTrue(description.isAggregatedDistribution());
        assertEquals(1, description.getElements().size());
        Distribution distribution = CdmBase.deproxy(description.getElements().iterator().next(), Distribution.class);
        assertEquals(2, distribution.getSources().size());
        assertTrue(sourceExists(distribution.getSources(), descLCA));
        assertTrue(sourceExists(distribution.getSources(), descLCAD));
    }

    /**
     * Test to check if {@link AggregationSourceMode#DESCRIPTION} works for toParentAggregation.
     */
    @Test
    @CdmDataSet(cleanSweep = true, value = {
            "/eu/etaxonomy/cdm/database/ClearDB_with_Terms_DataSet.xml",
            "/eu/etaxonomy/cdm/database/TermsDataSet-with_auditing_info.xml",
            "DistributionAggregationTest.xml"
    })
    public void test_areaRank_sourceType() {

        Set<Distribution> distributions_LCA = new HashSet<>();
        Distribution dist1 = newDistribution(book_a, yug_ko, PresenceAbsenceTerm.NATIVE(), "1");
        Distribution dist2 = newDistribution(book_a, yug_mn, PresenceAbsenceTerm.NATIVE(), "2");
        dist2.getSources().iterator().next().setType(OriginalSourceType.Other);
        distributions_LCA.add(dist1);
        distributions_LCA.add(dist2);

        addDistributions(T_LAPSANA_COMMUNIS_ALPINA_UUID, distributions_LCA);

        //aggregate
        TaxonNodeFilter.Builder builder = TaxonNodeFilter.builder()
                .rankMin(lowerRank.getUuid())
                .rankMax(upperRank.getUuid());
        DistributionAggregationConfiguration config = DistributionAggregationConfiguration.NewInstance(
                AggregationMode.byWithinTaxonAndToParent(), superAreas, builder.build(), monitor);
        config.setAggregatingSourceTypes(EnumSet.of(OriginalSourceType.PrimaryTaxonomicSource));
        config.setToParentSourceMode(AggregationSourceMode.ALL);
        commitAndStartNewTransaction();
        DeleteResult result = engine.invoke(config, repository);
        testStatusOk(result);
        commitAndStartNewTransaction();

        //test
        Taxon lapsana_communis_alpina = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_ALPINA_UUID);
        assertEquals(1, lapsana_communis_alpina.getDescriptions(DescriptionType.AGGREGATED_DISTRIBUTION).size());
        TaxonDescription description = lapsana_communis_alpina.getDescriptions(DescriptionType.AGGREGATED_DISTRIBUTION).iterator().next();
        assertEquals(1, description.getElements().size());
        Distribution distribution = CdmBase.deproxy(description.getElements().iterator().next(), Distribution.class);
        assertEquals(1, distribution.getSources().size());
        assertTrue(sourceExists(distribution.getSources(), book_a, "1"));
        assertFalse(sourceExists(distribution.getSources(), book_a, "2"));

        Taxon lapsana_communis = (Taxon) taxonService.load(T_LAPSANA_COMMUNIS_UUID);
        assertEquals(1, lapsana_communis.getDescriptions(DescriptionType.AGGREGATED_DISTRIBUTION).size());
        description = lapsana_communis.getDescriptions(DescriptionType.AGGREGATED_DISTRIBUTION).iterator().next();
        assertEquals(3, description.getElements().size());
        int testAll = 0;
        for(DescriptionElementBase deb : description.getElements()){
            distribution = CdmBase.deproxy(deb, Distribution.class);
            if(distribution.getArea().equals(yug)){
                assertEquals(1, distribution.getSources().size());
                testAll++;
            }else if(distribution.getArea().equals(yug_mn)){
                assertEquals(0, distribution.getSources().size());
                testAll = testAll+2;
            }else if(distribution.getArea().equals(yug_ko)){
                assertEquals(1, distribution.getSources().size());
                testAll = testAll+4;
            }
        }
        assertTrue(testAll == 7);
    }

    private Distribution newDistribution(Reference reference, NamedArea area, PresenceAbsenceTerm status,
            String microCitation) {

        Distribution distribution = Distribution.NewInstance(area, status);
        distribution.addPrimaryTaxonomicSource(reference, microCitation);
        return distribution;
    }

    /**
     * Creates a new description for the taxon identified by the UUIDs
     */
    private TaxonDescription addDistributions(UUID taxonUuid, Collection<Distribution> distributions) {
        Taxon taxon = (Taxon) taxonService.load(taxonUuid);
        if(taxon == null) {
            throw new NullPointerException("No taxon found for " + taxonUuid);
        }
        TaxonDescription description = TaxonDescription.NewInstance(taxon);
        descriptionDao.save(description);
        for (Distribution distribution : distributions) {
            description.addElement(distribution);
        }
        commitAndStartNewTransaction(null);
        return description;
    }

    private void removeDistributions(UUID taxonUuid, Distribution distribution) {
        Taxon taxon = (Taxon) taxonService.load(taxonUuid);
        if(taxon == null) {
            throw new NullPointerException("No taxon found for " + taxonUuid);
        }
        TaxonDescription deleteFrom = null;
        for (TaxonDescription description : taxon.getDescriptions()){
            if (!description.isAggregatedDistribution()){
                for (DescriptionElementBase deb : description.getElements()){
                    if (deb.equals(distribution)){
                        deleteFrom = description;
                    }
                }
            }
        }
        if (deleteFrom != null){
            deleteFrom.removeElement(distribution);
        }
        commitAndStartNewTransaction(null);
    }

    private String sourcesToString(DescriptionElementBase deb) {
        StringBuffer out = new StringBuffer();
        for ( DescriptionElementSource source : deb.getSources()) {
            out.append(source.getCitation()==null?"":source.getCitation().getTitle() + " : " + source.getCitationMicroReference() + ", ");
        }
        return out.toString();
    }

    private void testStatusOk(DeleteResult result) {
        if (result.getStatus() != DeleteResult.Status.OK){
            fail("Aggregation should have status OK but was " + result.toString());
            for (Exception ex : result.getExceptions()){
                ex.printStackTrace();
            }
        }
    }

    //@Test //  uncomment to create test data file//
    @Override
    public void createTestDataSet() throws FileNotFoundException {

        // --- References --- //
        Reference sec = ReferenceFactory.newDatabase();
        sec.setTitleCache("Test", true);
        Reference nomRef = ReferenceFactory.newBook();
        sec.setTitleCache("Sp.Pl.", true);

        referenceDao.save(sec, nomRef);

        // --- Taxa --- //
        //  Lapsana
        //        L. communis
        //            L. communis subsp. communis
        //            L. communis subsp. adenophora
        //            L. communis subsp. alpina
        //  Sonchella
        //        S. dentata
        //        S. stenoma
        IBotanicalName n_lapsana = TaxonNameFactory.NewBotanicalInstance(Rank.GENUS());
        n_lapsana.setTitleCache("Lapsana", true);
        Taxon t_lapsana = Taxon.NewInstance(n_lapsana, sec);
        t_lapsana.setUuid(T_LAPSANA_UUID);
        taxonService.save(t_lapsana);

        IBotanicalName n_lapsana_communis = TaxonNameFactory.NewBotanicalInstance(Rank.SPECIES());
        n_lapsana_communis.setTitleCache("L. communis", true);
        Taxon t_lapsana_communis = Taxon.NewInstance(n_lapsana_communis, sec);
        t_lapsana_communis.setUuid(T_LAPSANA_COMMUNIS_UUID);
        taxonService.save(t_lapsana_communis);

        IBotanicalName n_lapsana_communis_communis = TaxonNameFactory.NewBotanicalInstance(Rank.SUBSPECIES());
        n_lapsana_communis_communis.setTitleCache("L. communis subsp. communis", true);
        Taxon t_lapsana_communis_communis = Taxon.NewInstance(n_lapsana_communis_communis, sec);
        t_lapsana_communis_communis.setUuid(T_LAPSANA_COMMUNIS_COMMUNIS_UUID);
        taxonService.save(t_lapsana_communis_communis);

        IBotanicalName n_lapsana_communis_adenophora = TaxonNameFactory.NewBotanicalInstance(Rank.SUBSPECIES());
        n_lapsana_communis_adenophora.setTitleCache("L. communis subsp. adenophora", true);
        Taxon t_lapsana_communis_adenophora = Taxon.NewInstance(n_lapsana_communis_adenophora, sec);
        t_lapsana_communis_adenophora.setUuid(T_LAPSANA_COMMUNIS_ADENOPHORA_UUID);
        taxonService.save(t_lapsana_communis_adenophora);

        IBotanicalName n_lapsana_communis_alpina = TaxonNameFactory.NewBotanicalInstance(Rank.SUBSPECIES());
        n_lapsana_communis_alpina.setTitleCache("L. communis subsp. alpina", true);
        Taxon t_lapsana_communis_alpina = Taxon.NewInstance(n_lapsana_communis_alpina, sec);
        t_lapsana_communis_alpina.setUuid(T_LAPSANA_COMMUNIS_ALPINA_UUID);
        taxonService.save(t_lapsana_communis_alpina);

        // --- Classification --- //
        Classification classification = Classification.NewInstance("TestClassification");
        classification.setUuid(CLASSIFICATION_UUID);
        classificationService.save(classification);
        TaxonNode node_lapsana = classification.addChildTaxon(t_lapsana, sec, null);
        TaxonNode node_lapsana_communis = node_lapsana.addChildTaxon(t_lapsana_communis, sec, null);
        node_lapsana_communis.addChildTaxon(t_lapsana_communis_communis, sec, null);
        node_lapsana_communis.addChildTaxon(t_lapsana_communis_adenophora, sec, null);
        node_lapsana_communis.addChildTaxon(t_lapsana_communis_alpina, sec, null);

        // --- Distributions --- //
        // tdwg3 level YUG :  Yugoslavia
        // contains tdwg4 level areas :
        //   YUG-BH	Bosnia-Herzegovina
        //   YUG-CR	Croatia
        //   YUG-KO	Kosovo
        //   YUG-MA	Macedonia
        //   YUG-MN	Montenegro

        // assigning distribution information to taxa
        // expectations regarding the aggregation can be found in the comments below
//        TaxonDescription d_lapsana_communis_communis = TaxonDescription.NewInstance(t_lapsana_communis_communis);
//        d_lapsana_communis_communis.addElement(Distribution.NewInstance(
//                    TdwgArea.getAreaByTdwgAbbreviation("YUG-MN"),
//                    PresenceTerm.ENDEMIC_FOR_THE_RELEVANT_AREA() // should be ignored
//                    );

        commitAndStartNewTransaction(null);

        writeDbUnitDataSetFile(new String[] {
                "TAXONBASE", "TAXONNAME",
                "REFERENCE", "DESCRIPTIONELEMENTBASE", "DESCRIPTIONBASE",
                "AGENTBASE", "CLASSIFICATION",  "TAXONNODE",
                "HOMOTYPICALGROUP", "LANGUAGESTRING",
                "HIBERNATE_SEQUENCES"
         });
    }
}