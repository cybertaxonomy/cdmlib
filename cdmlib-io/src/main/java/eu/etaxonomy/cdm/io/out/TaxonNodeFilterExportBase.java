/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.out;

import java.io.File;

import eu.etaxonomy.cdm.io.common.CdmExportBase;
import eu.etaxonomy.cdm.io.common.mapping.out.IExportTransformer;
import eu.etaxonomy.cdm.model.taxon.Synonym;
import eu.etaxonomy.cdm.model.taxon.Taxon;

/**
 * @author muellera
 * @since 14.12.2026
 */
public abstract class TaxonNodeFilterExportBase<CONFIG extends TaxonNodeFilterExportConfiguratorBase<STATE, CONFIG>, STATE extends TaxonNodeFilterExportStateBase<CONFIG, STATE>>
        extends CdmExportBase<CONFIG, STATE, IExportTransformer, File>{

    private static final long serialVersionUID = -3229896134206106008L;


    /**
     * <code>true</code> if neither synonym has state publish nor
     * taxon node filter includes unpublished taxa.
     */
    protected boolean isUnpublished(CONFIG config, Synonym synonym) {
        return ! (synonym.isPublish()
                || config.getTaxonNodeFilter().isIncludeUnpublished());
    }

    /**
     * <code>true</code> if neither pro parte synonym or misapplied name has state publish nor
     * taxon node filter includes unpublished taxa.
     */
    protected boolean isUnpublished(CONFIG config, Taxon relatedSynonymOrMisappliedName) {
        return ! (relatedSynonymOrMisappliedName.isPublish()
                || config.getTaxonNodeFilter().isIncludeUnpublished());
    }
}