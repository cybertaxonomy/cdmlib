/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.common;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Component;

/**
 * Default in-memory index of export temp files. Suitable for remoting downloads
 * within one CDM server process.
 * <p>
 * A file is <em>registered</em> when export {@code finish} hands it to this store and
 * returns an {@link ExportFileHandle} token to the client. Until then it is only a
 * local path owned by the writer.
 * <p>
 * Cleanup:
 * <ul>
 *   <li>as soon as a {@link #read} has delivered the last byte (EOF reached)</li>
 *   <li>explicit {@link #release}</li>
 *   <li>safety net: automatic release after {@link #DEFAULT_TTL_MINUTES} if never fully read</li>
 * </ul>
 *
 * @author muellera
 * @since 15.12.2026
 */
@Component
public class ExportTempFileStore implements IExportTempFileStore {

    private static final Logger logger = LogManager.getLogger();

    /** Max time a registered file is kept if the client never finishes downloading. */
    public static final long DEFAULT_TTL_MINUTES = 30;

    private static volatile ExportTempFileStore instance;

    private final Map<UUID, Entry> entries = new ConcurrentHashMap<>();
    private final ScheduledExecutorService cleaner = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "export-temp-file-cleaner");
        t.setDaemon(true);
        return t;
    });

    public ExportTempFileStore() {
        instance = this;
    }

    /**
     * Process-wide store: the Spring bean after context start, otherwise a lazy fallback
     * (same instance once created).
     */
    public static ExportTempFileStore getShared() {
        ExportTempFileStore current = instance;
        if (current == null) {
            synchronized (ExportTempFileStore.class) {
                if (instance == null) {
                    instance = new ExportTempFileStore();
                }
                current = instance;
            }
        }
        return current;
    }

    @Override
    public ExportFileHandle register(Path file, String downloadFileName, String contentType) {
        if (file == null || !Files.isRegularFile(file)) {
            throw new IllegalArgumentException("Export temp file missing: " + file);
        }
        try {
            long size = Files.size(file);
            UUID token = UUID.randomUUID();
            String name = downloadFileName == null || downloadFileName.isBlank()
                    ? file.getFileName().toString()
                    : downloadFileName;
            String mime = contentType == null || contentType.isBlank()
                    ? "application/octet-stream"
                    : contentType;
            Entry entry = new Entry(file, name, mime, size);
            entries.put(token, entry);
            entry.ttlFuture = cleaner.schedule(() -> {
                if (entries.containsKey(token)) {
                    logger.info("Releasing unused export temp file after TTL (token={})", token);
                    release(token);
                }
            }, DEFAULT_TTL_MINUTES, TimeUnit.MINUTES);
            return new ExportFileHandle(token, name, mime, size);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot register export temp file: " + file, e);
        }
    }

    @Override
    public byte[] read(UUID token, long offset, int maxLength) {
        Entry entry = entries.get(token);
        if (entry == null) {
            throw new IllegalArgumentException("Unknown export file token: " + token);
        }
        if (offset < 0) {
            throw new IllegalArgumentException("offset must be >= 0");
        }
        if (maxLength <= 0) {
            return new byte[0];
        }
        if (offset >= entry.size) {
            // Nothing left to read — delete promptly (download finished or empty file).
            release(token);
            return new byte[0];
        }
        int toRead = (int) Math.min(maxLength, entry.size - offset);
        byte[] buffer = new byte[toRead];
        try (RandomAccessFile raf = new RandomAccessFile(entry.path.toFile(), "r")) {
            raf.seek(offset);
            int read = raf.read(buffer);
            if (read < 0) {
                release(token);
                return new byte[0];
            }
            byte[] result;
            if (read < buffer.length) {
                result = new byte[read];
                System.arraycopy(buffer, 0, result, 0, read);
            } else {
                result = buffer;
            }
            if (offset + result.length >= entry.size) {
                release(token);
            }
            return result;
        } catch (IOException e) {
            throw new IllegalStateException("Failed to read export file token " + token, e);
        }
    }

    @Override
    public void release(UUID token) {
        if (token == null) {
            return;
        }
        Entry entry = entries.remove(token);
        if (entry == null) {
            return;
        }
        cancelTtl(entry);
        try {
            Files.deleteIfExists(entry.path);
        } catch (IOException e) {
            logger.warn("Could not delete export temp file {}: {}", entry.path, e.getMessage());
        }
    }

    @Override
    public boolean contains(UUID token) {
        return token != null && entries.containsKey(token);
    }

    /** Reads the entire file (tests / small payloads only). */
    public byte[] readAll(UUID token) {
        Entry entry = entries.get(token);
        if (entry == null) {
            throw new IllegalArgumentException("Unknown export file token: " + token);
        }
        if (entry.size > Integer.MAX_VALUE) {
            throw new IllegalStateException("Export file too large to read at once: " + entry.size);
        }
        return read(token, 0, (int) entry.size);
    }

    private static void cancelTtl(Entry entry) {
        if (entry.ttlFuture != null) {
            entry.ttlFuture.cancel(false);
            entry.ttlFuture = null;
        }
    }

    private static final class Entry {
        private final Path path;
        private final String fileName;
        private final String contentType;
        private final long size;
        private volatile ScheduledFuture<?> ttlFuture;

        private Entry(Path path, String fileName, String contentType, long size) {
            this.path = path;
            this.fileName = fileName;
            this.contentType = contentType;
            this.size = size;
        }
    }
}
