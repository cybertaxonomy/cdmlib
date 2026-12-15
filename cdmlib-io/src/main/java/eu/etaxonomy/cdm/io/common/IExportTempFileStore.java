/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.common;

import java.nio.file.Path;
import java.util.UUID;

/**
 * Server-side store for temporary export files referenced by {@link ExportFileHandle}.
 * Reusable by any export that wants to avoid shipping large {@code byte[]} payloads
 * through remoting.
 * <p>
 * <strong>Registered</strong> means: after export finish the temp file is indexed here
 * under a token so the client can download it. The store owns the file and deletes it
 * when the download is complete, on {@link #release}, or after a TTL.
 *
 * @author muellera
 * @since 15.12.2026
 */
public interface IExportTempFileStore {

    /**
     * Registers an existing temp file for later download. Ownership of the file
     * moves to the store (it will delete the file on {@link #release(UUID)}, after
     * the last byte was read, or when the TTL expires).
     */
    ExportFileHandle register(Path file, String downloadFileName, String contentType);

    /**
     * Reads up to {@code maxLength} bytes starting at {@code offset}.
     * Returns an empty array when {@code offset} is at or beyond EOF.
     * Implementations may delete the file once EOF has been reached.
     */
    byte[] read(UUID token, long offset, int maxLength);

    /** Deletes the temp file and forgets the token (idempotent). */
    void release(UUID token);

    /** {@code true} when the token is known (file may still exist). */
    boolean contains(UUID token);
}
