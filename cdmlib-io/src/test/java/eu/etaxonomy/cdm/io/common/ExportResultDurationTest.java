/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;

/**
 * @author muellera
 * @since 15.12.2026
 */
public class ExportResultDurationTest {

    @Test
    public void testDurationLineInReport() {
        ExportResult result = ExportResult.NewInstance(ExportResultType.BYTE_ARRAY);
        LocalDateTime start = LocalDateTime.of(2026, 12, 15, 21, 0, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 15, 21, 1, 23);
        result.setExportPeriod(start, end);

        String durationLine = result.formatDurationLine();
        assertEquals("Duration: 1m 23s (2026-12-15 21:00:00 - 21:01:23)", durationLine);

        String report = result.createReport().toString();
        assertTrue(report.contains("Export was successfull."));
        assertTrue(report.contains(durationLine));

        result.setExportPeriod(start, LocalDateTime.of(2026, 12, 16, 0, 5, 0));
        assertEquals("Duration: 3h 5m 0s (2026-12-15 21:00:00 - 2026-12-16 00:05:00)",
                result.formatDurationLine());
    }

    @Test
    public void testHumanDurationFormatting() {
        assertEquals("250ms", ExportResult.formatHumanDuration(Duration.ofMillis(250)));
        assertEquals("45s", ExportResult.formatHumanDuration(Duration.ofSeconds(45)));
        assertEquals("1m 5s", ExportResult.formatHumanDuration(Duration.ofSeconds(65)));
        assertEquals("2h 3m 4s", ExportResult.formatHumanDuration(Duration.ofSeconds(2 * 3600 + 3 * 60 + 4)));
    }
}
