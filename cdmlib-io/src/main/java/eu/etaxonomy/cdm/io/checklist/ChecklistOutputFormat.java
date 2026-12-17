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
 * Target file format for {@link ChecklistClassificationExport}.
 *
 * @author muellera
 * @since 14.12.2026
 */
public enum ChecklistOutputFormat {

    /** Default spreadsheet format. */
    XLSX("xlsx"),
    CSV("csv"),
    /**
     * LibreOffice Calc spreadsheet. Not recommended for large exports: rows are
     * buffered in memory (ODFDOM) before writing the file.
     */
    ODS("ods");

    private final String fileExtension;

    private ChecklistOutputFormat(String fileExtension) {
        this.fileExtension = fileExtension;
    }

    public String getFileExtension() {
        return fileExtension;
    }

    public boolean isSpreadsheet() {
        return this == XLSX || this == ODS;
    }
}
