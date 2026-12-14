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
 * Where misapplied names and pro parte / partial synonyms are written when enabled.
 *
 * @author muellera
 * @since 14.12.2026
 */
public enum ChecklistRelatedNameTableMode {

    /**
     * Same table and layout rules as ordinary synonyms
     * ({@link ChecklistSynonymLayout}).
     */
    WITH_SYNONYMS,

    /** Always a dedicated table / sheet / CSV file. */
    SEPARATE_TABLE
}
