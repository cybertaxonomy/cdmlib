/**
* Copyright (C) 2023 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.out;

import java.io.File;

import eu.etaxonomy.cdm.filter.TaxonNodeFilter;
import eu.etaxonomy.cdm.io.common.ExportConfiguratorBase;
import eu.etaxonomy.cdm.io.common.mapping.out.IExportTransformer;

/**
 * @author a.mueller
 * @date 20.07.2023
 */
public abstract class TaxonNodeFilterExportConfiguratorBase<STATE extends TaxonNodeFilterExportStateBase<CONFIG,STATE>, CONFIG extends TaxonNodeFilterExportConfiguratorBase<STATE, CONFIG>>
        extends ExportConfiguratorBase<STATE, IExportTransformer, File> {

    private static final long serialVersionUID = 1663876643435871032L;


    private TaxonNodeFilter taxonNodeFilter = TaxonNodeFilter.NewInstance();

    private boolean doSynonyms = true;

    // ************************ CONSTRUCTOR ******************************/

    protected TaxonNodeFilterExportConfiguratorBase(IExportTransformer transformer) {
        super(transformer);
    }

    // ******************* GETTER / SETTER ***********************************/

    public TaxonNodeFilter getTaxonNodeFilter() {
        return taxonNodeFilter;
    }
    public void setTaxonNodeFilter(TaxonNodeFilter taxonNodeFilter) {
        this.taxonNodeFilter = taxonNodeFilter;
    }

    public boolean isDoSynonyms() {
        return doSynonyms;
    }
    public void setDoSynonyms(boolean doSynonyms) {
        this.doSynonyms = doSynonyms;
    }
}