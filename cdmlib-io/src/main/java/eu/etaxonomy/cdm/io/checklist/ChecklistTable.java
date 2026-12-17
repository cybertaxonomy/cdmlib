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
 * Logical output tables of the checklist export.
 *
 * @author muellera
 * @since 14.12.2026
 */
public enum ChecklistTable {

    CHECKLIST("checklist", "Checklist"),
    TAXA("taxa", "Taxa"),
    SYNONYMS("synonyms", "Synonyms"),
    RELATED_NAMES("relatedNames", "RelatedNames"),
    DISTRIBUTIONS("distributions", "Distributions"),
    STATISTICS("statistics", "Statistics");

    private final String fileBaseName;
    private final String sheetName;

    private ChecklistTable(String fileBaseName, String sheetName) {
        this.fileBaseName = fileBaseName;
        this.sheetName = sheetName;
    }

    public String getFileBaseName() {
        return fileBaseName;
    }

    public String getSheetName() {
        return sheetName;
    }

    public String csvFileName() {
        return fileBaseName + ".csv";
    }
}
