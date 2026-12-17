/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * @author muellera
 * @since 17.12.2026
 */
public class ChecklistStatisticsCollectorTest {

    @Test
    public void byRankTableMatchesPrintPubLayout() {
        ChecklistStatisticsCollector collector = new ChecklistStatisticsCollector(false);

        collector.recordAccepted(row("Species", 70), List.of());
        collector.recordAccepted(row("Genus", 50), List.of());
        collector.recordSynonym(row("Species", 70));
        collector.recordRelated(related("Species", 70, ChecklistRecordType.PRO_PARTE_SYNONYM));

        ChecklistStatisticsSheet sheet = collector.toSheet();
        assertArrayEquals(new String[] { "Rank", "Accepted taxa", "Synonyms", "Pro parte synonyms" },
                sheet.getHeaders());

        List<String[]> rows = sheet.getRows();
        assertEquals(3, rows.size());
        assertArrayEquals(new String[] { "Genus", "1", "0", "0" }, rows.get(0));
        assertArrayEquals(new String[] { "Species", "1", "1", "1" }, rows.get(1));
        assertArrayEquals(new String[] { "Total", "2", "1", "1" }, rows.get(2));
    }

    @Test
    public void byDistributionStatusSplitsAcceptedCounts() {
        ChecklistStatisticsCollector collector = new ChecklistStatisticsCollector(true);

        ChecklistRow accepted = row("Species", 70);
        ChecklistRow nativeDist = new ChecklistRow();
        nativeDist.setDistributionStatus("native");
        ChecklistRow introducedDist = new ChecklistRow();
        introducedDist.setDistributionStatus("introduced");

        collector.recordAccepted(accepted, List.of(nativeDist, introducedDist));
        collector.recordSynonym(row("Species", 70));

        ChecklistStatisticsSheet sheet = collector.toSheet();
        assertArrayEquals(
                new String[] { "Rank", "Status", "Accepted taxa", "Synonyms" },
                sheet.getHeaders());

        List<String[]> rows = sheet.getRows();
        assertEquals(4, rows.size());
        assertTrue(containsRow(rows, "Species", "introduced", "1", "0"));
        assertTrue(containsRow(rows, "Species", "native", "1", "0"));
        assertTrue(containsRow(rows, "Species", ChecklistStatisticsCollector.STATUS_NOT_APPLICABLE, "0", "1"));
        assertArrayEquals(new String[] { "Total", "", "2", "1" }, rows.get(rows.size() - 1));
    }

    @Test
    public void missingDistributionsUseNoneStatus() {
        ChecklistStatisticsCollector collector = new ChecklistStatisticsCollector(true);
        collector.recordAccepted(row("Family", 40), List.of());

        ChecklistStatisticsSheet sheet = collector.toSheet();
        assertTrue(containsRow(sheet.getRows(), "Family", ChecklistStatisticsCollector.STATUS_NONE, "1", "0"));
    }

    private static ChecklistRow row(String rank, int orderIndex) {
        ChecklistRow row = new ChecklistRow();
        row.setRank(rank);
        row.setRankOrderIndex(orderIndex);
        row.setRecordType(ChecklistRecordType.ACCEPTED);
        return row;
    }

    private static ChecklistRow related(String rank, int orderIndex, ChecklistRecordType type) {
        ChecklistRow row = row(rank, orderIndex);
        row.setRecordType(type);
        return row;
    }

    private static boolean containsRow(List<String[]> rows, String... expected) {
        for (String[] row : rows) {
            if (row.length != expected.length) {
                continue;
            }
            boolean match = true;
            for (int i = 0; i < expected.length; i++) {
                if (!expected[i].equals(row[i])) {
                    match = false;
                    break;
                }
            }
            if (match) {
                return true;
            }
        }
        return false;
    }
}
