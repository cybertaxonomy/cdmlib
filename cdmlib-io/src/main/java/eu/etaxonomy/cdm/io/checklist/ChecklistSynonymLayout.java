/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

/**
 * How synonym (and optionally related-name) rows are placed relative to accepted taxa.
 * <p>
 * Both layouts are stream-friendly: rows can be written in TaxonNodeFilter order.
 *
 * @author muellera
 * @since 14.12.2026
 */
public enum ChecklistSynonymLayout {

    /** Own table / sheet / CSV file. */
    SEPARATE_TABLE,

    /** Same table, immediately after the accepted taxon they belong to. */
    BELOW_TAXON
}
