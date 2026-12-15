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
 * How distribution rows are filtered when a single geographic area filter is set
 * on the taxon node filter.
 *
 * @author muellera
 * @since 15.12.2026
 */
public enum ChecklistDistributionAreaFilterMode {

    /**
     * Only the selected geo-filter area (default when a geo filter is present).
     */
    EXACT_GEO_AREA,

    /**
     * The selected geo-filter area and all its sub-areas as defined by the chosen
     * area term tree. Requires an area tree; only meaningful when the area has
     * children in that tree.
     */
    GEO_AREA_AND_SUBAREAS,

    /**
     * No area restriction on distribution rows (same as without a geo filter and
     * without an area tree).
     */
    NONE,

    /**
     * Restrict distribution rows to areas contained in the selected area term tree
     * (same as without a geo filter when an area tree is chosen).
     */
    AREA_TREE
}
