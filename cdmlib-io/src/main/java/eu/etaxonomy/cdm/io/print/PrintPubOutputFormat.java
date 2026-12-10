/**
 * Copyright (C) 2026 EDIT
 * European Distributed Institute of Taxonomy
 * http://www.e-taxonomy.eu
 *
 * The contents of this file are subject to the Mozilla Public License Version 1.1
 * See LICENSE.TXT at the top of this package for the full license terms.
 */
package eu.etaxonomy.cdm.io.print;

/**
 * Output formats supported by the Print Publication export.
 */
public enum PrintPubOutputFormat {

    ODT("odt"),
    PDF("pdf"),
    DOCX("docx");

    private final String fileExtension;

    PrintPubOutputFormat(String fileExtension) {
        this.fileExtension = fileExtension;
    }

    public String getFileExtension() {
        return fileExtension;
    }
}
