/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.common;

import java.io.Serializable;
import java.util.UUID;

/**
 * Reference to an export payload stored as a server-side temporary file.
 * Clients download the content via {@link eu.etaxonomy.cdm.io.service.IIOService}
 * using {@link #getToken()}.
 *
 * @author muellera
 * @since 15.12.2026
 */
public class ExportFileHandle implements Serializable {

    private static final long serialVersionUID = 1L;

    private UUID token;
    private String fileName;
    private String contentType;
    private long size;

    public ExportFileHandle() {
    }

    public ExportFileHandle(UUID token, String fileName, String contentType, long size) {
        this.token = token;
        this.fileName = fileName;
        this.contentType = contentType;
        this.size = size;
    }

    public UUID getToken() {
        return token;
    }

    public void setToken(UUID token) {
        this.token = token;
    }

    public String getFileName() {
        return fileName;
    }

    public void setFileName(String fileName) {
        this.fileName = fileName;
    }

    public String getContentType() {
        return contentType;
    }

    public void setContentType(String contentType) {
        this.contentType = contentType;
    }

    public long getSize() {
        return size;
    }

    public void setSize(long size) {
        this.size = size;
    }

    @Override
    public String toString() {
        return "ExportFileHandle[token=" + token + ", fileName=" + fileName + ", size=" + size + "]";
    }
}
