/**
* Copyright (C) 2017 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.common;

/**
 * @author k.luther
 * @since 17.03.2017
 */
public enum ExportResultType {
    BYTE_ARRAY,
    LIST_BYTE_ARRAY,
    MAP_BYTE_ARRAY,
    /**
     * Payload lives in a server-side temp file; {@link ExportDataWrapper} holds an
     * {@link ExportFileHandle}. Clients download via {@code IIOService#readExportFile}.
     */
    FILE_HANDLE
    ;
}