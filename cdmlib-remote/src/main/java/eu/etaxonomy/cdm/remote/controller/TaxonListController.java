/**
 * Copyright (C) 2009 EDIT European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version
 * 1.1 See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.remote.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.apache.commons.lang3.BooleanUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.InitBinder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.bind.annotation.RequestParam;

import eu.etaxonomy.cdm.api.filter.MatchMode;
import eu.etaxonomy.cdm.api.filter.Restriction;
import eu.etaxonomy.cdm.api.service.IClassificationService;
import eu.etaxonomy.cdm.api.service.ITaxonNodeService;
import eu.etaxonomy.cdm.api.service.ITaxonService;
import eu.etaxonomy.cdm.api.service.ITermService;
import eu.etaxonomy.cdm.api.service.TaxaAndNamesSearchMode;
import eu.etaxonomy.cdm.api.service.config.FindTaxaAndNamesConfiguratorImpl;
import eu.etaxonomy.cdm.api.service.config.IFindTaxaAndNamesConfigurator;
import eu.etaxonomy.cdm.api.service.dto.IdentifiedEntityDTO;
import eu.etaxonomy.cdm.api.service.dto.MarkedEntityDTO;
import eu.etaxonomy.cdm.api.service.pager.Pager;
import eu.etaxonomy.cdm.api.service.search.LuceneMultiSearchException;
import eu.etaxonomy.cdm.api.service.search.LuceneParseException;
import eu.etaxonomy.cdm.api.service.search.SearchResult;
import eu.etaxonomy.cdm.model.common.CdmBase;
import eu.etaxonomy.cdm.model.common.IdentifiableEntity;
import eu.etaxonomy.cdm.model.common.Language;
import eu.etaxonomy.cdm.model.common.MarkerType;
import eu.etaxonomy.cdm.model.description.DescriptionElementBase;
import eu.etaxonomy.cdm.model.description.Feature;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.NomenclaturalCode;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.taxon.Classification;
import eu.etaxonomy.cdm.model.taxon.Synonym;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonBase;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.model.term.DefinedTermBase;
import eu.etaxonomy.cdm.model.term.IdentifierType;
import eu.etaxonomy.cdm.persistence.query.NameSearchOrder;
import eu.etaxonomy.cdm.persistence.query.OrderHint;
import eu.etaxonomy.cdm.persistence.query.TaxonTitleType;
import eu.etaxonomy.cdm.remote.controller.util.PagerParameters;
import eu.etaxonomy.cdm.remote.editor.DefinedTermBaseList;
import eu.etaxonomy.cdm.remote.editor.MatchModePropertyEditor;
import eu.etaxonomy.cdm.remote.editor.RankPropertyEditor;
import eu.etaxonomy.cdm.remote.editor.TermBaseListPropertyEditor;
import eu.etaxonomy.cdm.remote.editor.TermBasePropertyEditor;
import eu.etaxonomy.cdm.remote.editor.UuidList;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * TODO write controller documentation
 *
 * @author a.kohlbecker
 * @since 20.03.2009
 */
@Controller
@Tag(name = "taxon")
@RequestMapping(value = {"/taxon"})
public class TaxonListController extends AbstractIdentifiableListController<TaxonBase, ITaxonService> {

    private static final Logger logger = LogManager.getLogger();

    private static final List<String> SIMPLE_TAXON_INIT_STRATEGY = DEFAULT_INIT_STRATEGY;

    protected List<String> getSimpleTaxonInitStrategy() {
        return SIMPLE_TAXON_INIT_STRATEGY;
    }

    public TaxonListController(){
        super();
        setInitializationStrategy(Arrays.asList(new String[]{
                "$",
                "annotations.$",
                "annotations.annotationType.$",
                "annotations.annotationType.includes.$",
                "name.nomenclaturalSource.citation"
                }));
    }

    @Override
    @Autowired
    public void setService(ITaxonService service) {
        this.service = service;
    }

    @Autowired
    private IClassificationService classificationService;

    @Autowired
    private ITaxonNodeService taxonNodeService;

    @Autowired
    private ITermService termService;

    @InitBinder
    @Override
    public void initBinder(WebDataBinder binder) {
        super.initBinder(binder);
        binder.registerCustomEditor(DefinedTermBaseList.class, new TermBaseListPropertyEditor<NamedArea>(termService));
        binder.registerCustomEditor(MatchMode.class, new MatchModePropertyEditor());
        binder.registerCustomEditor(Rank.class, new RankPropertyEditor());
        binder.registerCustomEditor(PresenceAbsenceTerm.class, new TermBasePropertyEditor<PresenceAbsenceTerm>(termService));
    }

    /**
     * Find Taxa, Synonyms, Common Names by name, either globally or in a specific geographic area.
     * <p>
     * URI: <b>taxon&#x002F;search</b>
     *
     * @param query
     *            the string to query for. Since the wildcard character '*'
     *            internally always is appended to the query string, a search
     *            always compares the query string with the beginning of a name.
     *            - <i>required parameter</i>
     * @param classificationUuid
     *            the {@link UUID} of the {@link Classification} to which the
     *            search is to be restricted. - <i>optional parameter</i>
     * @param areas
     *            restrict the search to a set of geographic {@link NamedArea}s.
     *            The parameter currently takes a list of TDWG area labels.
     *            - <i>optional parameter</i>
     * @param pageIndex
     *            the number of the page to be returned, the first page has the
     *            pageNumber = 1 - <i>optional parameter</i>
     * @param pageSize
     *            the maximum number of entities returned per page (can be -1
     *            to return all entities in a single page) - <i>optional parameter</i>
     * @param doTaxa
     *            weather to search for instances of {@link Taxon} - <i>optional parameter</i>
     * @param doSynonyms
     *            weather to search for instances of {@link Synonym} - <i>optional parameter</i>
     * @param doTaxaByCommonNames
     *            for instances of {@link Taxon} by a common name used - <i>optional parameter</i>
     * @return a Pager on a list of {@link IdentifiableEntity}s initialized by
     *         the following strategy {@link #SIMPLE_TAXON_INIT_STRATEGY}
     * @throws IOException
     * @throws LuceneMultiSearchException
     * @throws ParseException
     */
    @RequestMapping(method = RequestMethod.GET, value={"search"})
    public Pager<SearchResult<TaxonBase>> doSearch(
            @RequestParam(value = "query", required = true) String query,
            @RequestParam(value = "tree", required = false) UUID classificationUuid,
            @RequestParam(value = "subtree", required = false) UUID subtreeUuid,
            @RequestParam(value = "area", required = false) DefinedTermBaseList<NamedArea> areaList,
            @RequestParam(value = "status", required = false) PresenceAbsenceTerm[] status,
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @RequestParam(value = "doTaxa", required = false) Boolean doTaxa,
            @RequestParam(value = "doSynonyms", required = false) Boolean doSynonyms,
            @RequestParam(value = "doMisappliedNames", required = false) Boolean doMisappliedNames,
            @RequestParam(value = "doTaxaByCommonNames", required = false) Boolean doTaxaByCommonNames,
            HttpServletRequest request,
            HttpServletResponse response
            ) throws IOException, LuceneParseException, LuceneMultiSearchException {

        boolean includeUnpublished = NO_UNPUBLISHED;


        logger.info("doSearch() " + requestPathAndQuery(request) );

        Set<NamedArea> areaSet = null;
        if(areaList != null){
            areaSet = new HashSet<>(areaList.size());
            areaSet.addAll(areaList);
            TaxonListController.includeAllSubAreas(areaSet, termService);
        }

        PagerParameters pagerParams = new PagerParameters(pageSize, pageIndex);
        pagerParams.normalizeAndValidate(response);

        // TODO change type of do* parameters  to TaxaAndNamesSearchMode
        EnumSet<TaxaAndNamesSearchMode> searchModes = EnumSet.noneOf(TaxaAndNamesSearchMode.class);
        if(BooleanUtils.toBoolean(doTaxa)) {
            searchModes.add(TaxaAndNamesSearchMode.doTaxa);
        }
        if(BooleanUtils.toBoolean(doSynonyms)) {
            searchModes.add(TaxaAndNamesSearchMode.doSynonyms);
        }
        if(BooleanUtils.toBoolean(doMisappliedNames)) {
            searchModes.add(TaxaAndNamesSearchMode.doMisappliedNames);
        }
        if(BooleanUtils.toBoolean(doTaxaByCommonNames)) {
            searchModes.add(TaxaAndNamesSearchMode.doTaxaByCommonNames);
        }
        if(includeUnpublished) {
            searchModes.add(TaxaAndNamesSearchMode.includeUnpublished);
        }

        Classification classification = getClassificationOrError(classificationUuid, classificationService, response);
        TaxonNode subtree = getSubtreeOrError(subtreeUuid, taxonNodeService, response);

        Set<PresenceAbsenceTerm> statusSet = null;
        if(status != null) {
            statusSet = new HashSet<>(Arrays.asList(status));
        }

        return service.findTaxaAndNamesByFullText(searchModes, query,
                classification, subtree, areaSet, statusSet, null,
                false, pagerParams.getPageSize(), pagerParams.getPageIndex(),
                OrderHint.NOMENCLATURAL_SORT_ORDER.asList(), getSimpleTaxonInitStrategy());
    }

    /**
     * Find Taxa, Synonyms, Common Names by name, either globally or in a specific geographic area.
     * <p>
     * URI: <b>&#x002F;{datasource-name}&#x002F;portal&#x002F;taxon&#x002F;find</b>
     *
     * @param query
     *            the string to query for. Since the wildcard character '*'
     *            internally always is appended to the query string, a search
     *            always compares the query string with the beginning of a name.
     *            - <i>required parameter</i>
     * @param treeUuid
     *            the {@link UUID} of a {@link Classification} to which the
     *            search is to be restricted. - <i>optional parameter</i>
     * @param areas
     *            restrict the search to a set of geographic {@link NamedArea}s.
     *            The parameter currently takes a list of TDWG area labels.
     *            - <i>optional parameter</i>
     * @param pageIndex
     *            the number of the page to be returned, the first page has the
     *            pageNumber = 1 - <i>optional parameter</i>
     * @param pageSize
     *            the maximum number of entities returned per page (can be -1
     *            to return all entities in a single page) - <i>optional parameter</i>
     * @param doTaxa
     *            weather to search for instances of {@link Taxon} - <i>optional parameter</i>
     * @param doSynonyms
     *            weather to search for instances of {@link Synonym} - <i>optional parameter</i>
     * @param doTaxaByCommonNames
     *            for instances of {@link Taxon} by a common name used - <i>optional parameter</i>
     * @param matchMode
     *           valid values are "EXACT", "BEGINNING", "ANYWHERE", "END" (case sensitive !!!)
     * @return a Pager on a list of {@link IdentifiableEntity}s initialized by
     *         the following strategy {@link #SIMPLE_TAXON_INIT_STRATEGY}
     * @throws IOException
     */
    @RequestMapping(method = RequestMethod.GET, value={"find"})
    public Pager<IdentifiableEntity> doFind(
            @RequestParam(value = "query", required = true) String query,
            @RequestParam(value = "tree", required = false) UUID classificationUuid,
            @RequestParam(value = "subtree", required = false) UUID subtreeUuid,
            @RequestParam(value = "area", required = false) DefinedTermBaseList<NamedArea> areaList,
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @RequestParam(value = "doTaxa", required = false) Boolean doTaxa,
            @RequestParam(value = "doSynonyms", required = false) Boolean doSynonyms,
            @RequestParam(value = "doMisappliedNames", required = false) Boolean doMisappliedNames,
            @RequestParam(value = "doTaxaByCommonNames", required = false) Boolean doTaxaByCommonNames,
            @RequestParam(value = "matchMode", required = false) MatchMode matchMode,
            @RequestParam(value = "order", required = false, defaultValue="ALPHA") NameSearchOrder order,
            @RequestParam(value = "includeAuthors", required = false) Boolean includeAuthors,
            HttpServletRequest request,
            HttpServletResponse response
            )
             throws IOException {

        boolean includeUnpublished = NO_UNPUBLISHED;

        logger.info("doFind() " + requestPathAndQuery(request));

        PagerParameters pagerParams = new PagerParameters(pageSize, pageIndex);
        pagerParams.normalizeAndValidate(response);

        IFindTaxaAndNamesConfigurator config = FindTaxaAndNamesConfiguratorImpl.NewInstance();
        config.setIncludeUnpublished(includeUnpublished);
        config.setPageNumber(pagerParams.getPageIndex());
        config.setPageSize(pagerParams.getPageSize());
        config.setTitleSearchString(query);
        config.setDoTaxa(doTaxa!= null ? doTaxa : Boolean.FALSE );
        config.setDoSynonyms(doSynonyms != null ? doSynonyms : Boolean.FALSE );
        config.setDoMisappliedNames(doMisappliedNames != null ? doMisappliedNames : Boolean.FALSE);
        config.setDoTaxaByCommonNames(doTaxaByCommonNames != null ? doTaxaByCommonNames : Boolean.FALSE );
        config.setMatchMode(matchMode != null ? matchMode : MatchMode.BEGINNING);
        config.setTaxonPropertyPath(getSimpleTaxonInitStrategy());
        config.setNamedAreas(areaList != null ? new HashSet<>(areaList) : null);
        config.setDoIncludeAuthors(includeAuthors != null ? includeAuthors : Boolean.FALSE);
        config.setOrder(order);

        if(classificationUuid != null){
            Classification classification = classificationService.find(classificationUuid);
            config.setClassification(classification);
        }

        TaxonNode subtree = getSubtreeOrError(subtreeUuid, taxonNodeService, response);
        config.setSubtree(subtree);

        return service.findTaxaAndNames(config);
    }

    /**
     * @param clazz
     * @param queryString
     * @param treeUuid TODO unimplemented in TaxonServiceImpl !!!!
     * @param languages
     * @param pageIndex
     * @param pageSize
     * @param request
     * @param response
     * @return
     * @throws IOException
     * @throws ParseException
     */
    @RequestMapping(method = RequestMethod.GET, value={"findByDescriptionElementFullText"})
    public Pager<SearchResult<TaxonBase>> doFindByDescriptionElementFullText(
            @RequestParam(value = "clazz", required = false) Class<? extends DescriptionElementBase> clazz,
            @RequestParam(value = "query", required = true) String queryString,
            @RequestParam(value = "tree", required = false) UUID treeUuid,
            @RequestParam(value = "subtree", required = false) UUID subtreeUuid,
            @RequestParam(value = "features", required = false) UuidList featureUuids,
            @RequestParam(value = "languages", required = false) List<Language> languages,
            @RequestParam(value = "hl", required = false) Boolean highlighting,
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            HttpServletRequest request,
            HttpServletResponse response
            )
             throws IOException, LuceneParseException {

         logger.info("findByDescriptionElementFullText : " + requestPathAndQuery(request) );

         PagerParameters pagerParams = new PagerParameters(pageSize, pageIndex);
         pagerParams.normalizeAndValidate(response);

         if(highlighting == null){
             highlighting = false;
         }

         Classification classification = getClassificationOrError(treeUuid, classificationService, response);
         TaxonNode subtree = getSubtreeOrError(subtreeUuid, taxonNodeService, response);

         List<Feature> features = null;
         if(featureUuids != null){
            features = new ArrayList<>(featureUuids.size());
            for(UUID uuid : featureUuids){
                //TODO error if null
                Feature feature = (Feature) termService.find(uuid);
                features.add(feature);
            }
         }

         Pager<SearchResult<TaxonBase>> pager = service.findByDescriptionElementFullText(
                clazz, queryString, classification, subtree, features, languages, highlighting,
                pagerParams.getPageSize(), pagerParams.getPageIndex(),
                ((List<OrderHint>)null), getSimpleTaxonInitStrategy());
         return pager;
    }

    @RequestMapping(method = RequestMethod.GET, value={"findByFullText"})
    public Pager<SearchResult<TaxonBase>> doFindByFullText(
            @RequestParam(value = "clazz", required = false) Class<? extends TaxonBase> clazz,
            @RequestParam(value = "query", required = true) String queryString,
            @RequestParam(value = "tree", required = false) UUID classificationUuid,
            @RequestParam(value = "subtree", required = false) UUID subtreeUuid,
            @RequestParam(value = "languages", required = false) List<Language> languages,
            @RequestParam(value = "hl", required = false) Boolean highlighting,
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            HttpServletRequest request,
            HttpServletResponse response
            )
             throws IOException, LuceneParseException {

        boolean includeUnpublished = NO_UNPUBLISHED;

        logger.info("doFindByFullText() " + requestPathAndQuery(request)  );

        PagerParameters pagerParams = new PagerParameters(pageSize, pageIndex);
        pagerParams.normalizeAndValidate(response);

        if(highlighting == null){
            highlighting = false;
        }

        Classification classification = null;
        if(classificationUuid != null){
            classification = classificationService.find(classificationUuid);
        }
        TaxonNode subtree = getSubtreeOrError(subtreeUuid, taxonNodeService, response);

        Pager<SearchResult<TaxonBase>> pager = service.findByFullText(clazz, queryString, classification, subtree,
                includeUnpublished,
                languages, highlighting, pagerParams.getPageSize(), pagerParams.getPageIndex(), ((List<OrderHint>) null),
                initializationStrategy);
        return pager;
    }

    /**
     * @deprecated see {@link ITaxonService#findByEverythingFullText(String, Classification, boolean, List, boolean, Integer, Integer, List, List)}
     */
    @RequestMapping(method = RequestMethod.GET, value={"findByEverythingFullText"})
    @Deprecated
    public Pager<SearchResult<TaxonBase>> doFindByEverythingFullText(
            @RequestParam(value = "clazz", required = false) Class<? extends TaxonBase> clazz,
            @RequestParam(value = "query", required = true) String queryString,
            @RequestParam(value = "tree", required = false) UUID treeUuid,
            @RequestParam(value = "subtree", required = false) UUID subtreeUuid,
            @RequestParam(value = "languages", required = false) List<Language> languages,
            @RequestParam(value = "hl", required = false) Boolean highlighting,
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            HttpServletRequest request,
            HttpServletResponse response
            )
            throws IOException, LuceneParseException, LuceneMultiSearchException {

         logger.info("findByEverythingFullText : " + requestPathAndQuery(request) );

         boolean includeUnpublished = NO_UNPUBLISHED;

         PagerParameters pagerParams = new PagerParameters(pageSize, pageIndex);
         pagerParams.normalizeAndValidate(response);

         if(highlighting == null){
             highlighting = false;
         }

         Classification classification = null;
         if(treeUuid != null){
            classification = classificationService.find(treeUuid);
         }
         TaxonNode subtree = getSubtreeOrError(subtreeUuid, taxonNodeService, response);

         Pager<SearchResult<TaxonBase>> pager = service.findByEverythingFullText(
                queryString, classification, subtree, includeUnpublished, languages, highlighting,
                pagerParams.getPageSize(), pagerParams.getPageIndex(),
                ((List<OrderHint>)null), initializationStrategy);
         return pager;
    }

    /**
     * @param areaSet
     */
    static public void includeAllSubAreas(Set<NamedArea> areaSet, ITermService termService) {
        Collection<NamedArea> tmpAreas = new HashSet<>(areaSet);
        // expand all areas to include also the sub areas
        Pager<NamedArea> pager = null;
        while(true){
            pager = termService.getIncludes(tmpAreas, 1000, null, null);
            if(pager.getCount() == 0){
                break;
            }
            tmpAreas = pager.getRecords();
            tmpAreas.removeAll(areaSet);
            areaSet.addAll(tmpAreas);
        }
    }

    @RequestMapping(value = "findBestMatchingTaxon", method = RequestMethod.GET)
    public TaxonBase doFindBestMatchingTaxon(
            @RequestParam(value = "query", required = true) String taxonName,
            HttpServletRequest request,
            HttpServletResponse response)throws IOException {

        logger.info("doFindBestMatchingTaxon : " + requestPathAndQuery(request) );

        Taxon bestMatchingTaxon =  service.findBestMatchingTaxon(taxonName);

        return bestMatchingTaxon;
    }

    /**
     * list IdentifiableEntity objects by identifiers
     *
     * @param type
     * @param identifierType
     * @param identifier
     * @param pageIndex
     * @param pageSize
     * @param matchMode
     * @param request
     * @param response
     * @return
     * @see AbstractIdentifiableListController#doFindByIdentifier(Class, String, String, Integer, Integer, MatchMode, Boolean, HttpServletRequest, HttpServletResponse)
     * @throws IOException
     */
    @RequestMapping(method = RequestMethod.GET, value={"findByIdentifier"}, params={"subtree"})
    public <T extends TaxonBase>  Pager<IdentifiedEntityDTO<T>> doFindByIdentifier(
            @RequestParam(value = "class", required = false) Class<T> type,
            @RequestParam(value = "identifierType", required = false) UUID identifierType,
            @RequestParam(value = "identifier", required = false) String identifier,
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @RequestParam(value = "matchMode", required = false) MatchMode matchMode,
            @RequestParam(value = "includeEntity", required = false, defaultValue="false") Boolean includeEntity,
            @RequestParam(value = "subtree", required = true) UUID subtreeUuid,
            HttpServletRequest request,
            HttpServletResponse response
            )
             throws IOException {

        IdentifierType definedTerm = null;
        if(identifierType != null){
            definedTerm = CdmBase.deproxy(termService.find(identifierType), IdentifierType.class);
        }

        TaxonNode subTree;
        Classification cl = classificationService.load(subtreeUuid);
        if (cl != null){
            subTree = cl.getRootNode();
        }else{
            subTree = taxonNodeService.find(subtreeUuid);
        }

        logger.info("doFindByIdentifier [subtreeUuid]  : " + request.getRequestURI() + "?" + request.getQueryString() );

        PagerParameters pagerParams = new PagerParameters(pageSize, pageIndex).normalizeAndValidate(response);

        matchMode = matchMode != null ? matchMode : MatchMode.EXACT;
        return service.findByIdentifier(type, identifier, definedTerm , subTree, matchMode, includeEntity, pagerParams.getPageSize(), pagerParams.getPageIndex(), initializationStrategy);
    }

    /**
     * List taxa by markers using a subtree filter
     *
     * @param type
     * @param markerType
     * @param value
     * @param pageIndex
     * @param pageSize
     * @param request
     * @param response
     * @return
     * @see AbstractIdentifiableListController#doFindByMarker(Class, UUID, Boolean, Integer, Integer, Boolean, HttpServletRequest, HttpServletResponse)
     * @see TaxonListController#doFindByIdentifier(Class, UUID, String, Integer, Integer, MatchMode, Boolean, UUID, HttpServletRequest, HttpServletResponse)
     * @see AbstractIdentifiableListController#doFindByIdentifier(Class, String, String, Integer, Integer, MatchMode, Boolean, HttpServletRequest, HttpServletResponse)
     * @throws IOException
     */
    @RequestMapping(method = RequestMethod.GET, value={"findByMarker"}, params={"subtree"})
    public <T extends TaxonBase>  Pager<MarkedEntityDTO<T>> doFindByMarker(
            @RequestParam(value = "class", required = false) Class<T> type,
            @RequestParam(value = "markerType", required = true) UUID markerTypeUuid,
            @RequestParam(value = "value", required = false) Boolean value,
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            @RequestParam(value = "includeEntity", required = false, defaultValue="false") Boolean includeEntity,
            @RequestParam(value = "subtree", required = true) UUID subtreeUuid,
            @RequestParam(value = "titleType", required = false) TaxonTitleType titleType,
            HttpServletRequest request,
            HttpServletResponse response
            )
            throws IOException {

        MarkerType markerType = null;
        if(markerTypeUuid != null){
            DefinedTermBase<?> term = CdmBase.deproxy(termService.find(markerTypeUuid), MarkerType.class);
            if (term != null && term.isInstanceOf(MarkerType.class)){
                markerType = CdmBase.deproxy(term, MarkerType.class);
            }
        }

        TaxonNode subTree;
        Classification cl = classificationService.load(subtreeUuid);
        if (cl != null){
            subTree = cl.getRootNode();
        }else{
            subTree = taxonNodeService.find(subtreeUuid);
        }

        if (logger.isDebugEnabled()){logger.info("doFindByMarker [subtreeUuid]  : " + request.getRequestURI() + "?" + request.getQueryString() );}

        PagerParameters pagerParams = new PagerParameters(pageSize, pageIndex).normalizeAndValidate(response);
        return service.findByMarker(type, markerType, value, subTree, includeEntity, titleType, pagerParams.getPageSize(), pagerParams.getPageIndex(), initializationStrategy);
    }

    @RequestMapping(value = "doFindByNameParts", method = RequestMethod.GET)
    public Pager<TaxonBase> doFindByNameParts(
            @RequestParam(value = "genusOrUninomial", required = false) String genusOrUninomial,
            @RequestParam(value = "infragenericEpithet", required = false) String infragenericEpithet,
            @RequestParam(value = "specificEpithet", required = false) String specificEpithet,
            @RequestParam(value = "infraspecificEpithet", required = false) String infraspecificEpithet,
            @RequestParam(value = "authorshipCache", required = false) String authorshipCache,
            @RequestParam(value = "rankUuid", required = false) UUID rankUuid,
            //TODO nameTypes/nomenclaturalCodes #10818
            @RequestParam(value = "pageIndex", required = false) Integer pageIndex,
            @RequestParam(value = "pageSize", required = false) Integer pageSize,
            HttpServletRequest request,
            HttpServletResponse response)throws IOException {

        EnumSet<NomenclaturalCode> nameTypes = null;
        logger.info("doFindByNameParts : " + requestPathAndQuery(request) );

        if (genusOrUninomial == null && infragenericEpithet == null && specificEpithet == null && infraspecificEpithet == null){
            response.sendError(404 , "At least 1 name part must be defined " );
            return null;
        }

        Rank rank = null;
        if (rankUuid != null){
             rank = findRank(rankUuid);
        }

        Pager<TaxonBase> result = service.findTaxaByName(null, genusOrUninomial, infragenericEpithet, specificEpithet, infraspecificEpithet,
                authorshipCache, rank, nameTypes, pageSize, pageIndex, initializationStrategy);

        return result;
    }

    @Override
    protected Pager<TaxonBase> pageByRestrictions(Class<TaxonBase> type, List<String> initStrategy, OrderHintPreset orderBy,
            PagerParameters pagerParameters, ArrayList<Restriction<?>> restrictions) {
        return service.page(type, restrictions, pagerParameters.getPageSize(), pagerParameters.getPageIndex(), orderBy.orderHints(), initStrategy, false);
    }

    private Rank findRank(UUID rankUuid) {
        Rank rank = null;
        if(rankUuid != null){
            DefinedTermBase<?> definedTermBase =  termService.find(rankUuid);
            if(definedTermBase instanceof Rank){
                rank = (Rank) definedTermBase;
            } else {
               throw new IllegalArgumentException("DefinedTermBase is not a Rank");
            }
        }
        return rank;
    }

}
