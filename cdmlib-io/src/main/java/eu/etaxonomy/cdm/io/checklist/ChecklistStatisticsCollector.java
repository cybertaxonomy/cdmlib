/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import org.apache.commons.lang3.StringUtils;

/**
 * Collects checklist statistics in the Print Publication by-rank layout
 * (ranks as rows, entity kinds as columns, plus a total row). Optionally splits
 * accepted-taxon counts by distribution status as a third dimension.
 *
 * @author muellera
 * @since 17.12.2026
 */
public class ChecklistStatisticsCollector {

    static final String STATUS_NONE = "(none)";
    static final String STATUS_NOT_APPLICABLE = "—";

    private final boolean byDistributionStatus;
    private final Totals totals = new Totals();

    public ChecklistStatisticsCollector(boolean byDistributionStatus) {
        this.byDistributionStatus = byDistributionStatus;
    }

    public void recordAccepted(ChecklistRow acceptedRow, List<ChecklistRow> distributionRows) {
        if (byDistributionStatus) {
            for (String status : distinctStatuses(distributionRows)) {
                totals.accepted++;
                increment(acceptedRow, status, StatKind.ACCEPTED);
            }
        } else {
            totals.accepted++;
            increment(acceptedRow, null, StatKind.ACCEPTED);
        }
    }

    public void recordSynonym(ChecklistRow synonymRow) {
        totals.synonyms++;
        increment(synonymRow, STATUS_NOT_APPLICABLE, StatKind.SYNONYM);
    }

    public void recordRelated(ChecklistRow relatedRow) {
        if (relatedRow == null || relatedRow.getRecordType() == null) {
            return;
        }
        ChecklistRecordType recordType = relatedRow.getRecordType();
        if (isMisapplied(recordType)) {
            totals.misapplied++;
            increment(relatedRow, STATUS_NOT_APPLICABLE, StatKind.MISAPPLIED);
        } else if (isProParte(recordType)) {
            totals.proParte++;
            increment(relatedRow, STATUS_NOT_APPLICABLE, StatKind.PRO_PARTE);
        }
    }

    public ChecklistStatisticsSheet toSheet() {
        List<StatColumn> columns = statisticColumns();
        List<String> headerList = new ArrayList<>();
        headerList.add("Rank");
        if (byDistributionStatus) {
            headerList.add("Status");
        }
        for (StatColumn column : columns) {
            headerList.add(column.header);
        }

        List<String[]> dataRows = new ArrayList<>();
        for (Map.Entry<RowKey, Totals> entry : totals.byRow.entrySet()) {
            dataRows.add(values(entry.getKey(), entry.getValue(), columns));
        }
        dataRows.add(values(RowKey.total(byDistributionStatus), totals, columns));

        return new ChecklistStatisticsSheet(headerList.toArray(new String[0]), dataRows);
    }

    private String[] values(RowKey key, Totals rowTotals, List<StatColumn> columns) {
        List<String> values = new ArrayList<>();
        values.add(key.rankLabel);
        if (byDistributionStatus) {
            values.add(key.statusLabel);
        }
        for (StatColumn column : columns) {
            values.add(Integer.toString(column.value(rowTotals)));
        }
        return values.toArray(new String[0]);
    }

    private List<StatColumn> statisticColumns() {
        List<StatColumn> columns = new ArrayList<>();
        columns.add(StatColumn.ACCEPTED);
        columns.add(StatColumn.SYNONYMS);
        if (totals.proParte > 0) {
            columns.add(StatColumn.PRO_PARTE);
        }
        if (totals.misapplied > 0) {
            columns.add(StatColumn.MISAPPLICATIONS);
        }
        return columns;
    }

    private void increment(ChecklistRow row, String statusLabel, StatKind kind) {
        RowKey key = RowKey.from(row, byDistributionStatus ? statusLabel : null);
        Totals rowTotals = totals.byRow.computeIfAbsent(key, k -> new Totals());
        switch (kind) {
        case ACCEPTED -> rowTotals.accepted++;
        case SYNONYM -> rowTotals.synonyms++;
        case MISAPPLIED -> rowTotals.misapplied++;
        case PRO_PARTE -> rowTotals.proParte++;
        }
    }

    private static Set<String> distinctStatuses(List<ChecklistRow> distributionRows) {
        Set<String> statuses = new LinkedHashSet<>();
        if (distributionRows != null) {
            for (ChecklistRow row : distributionRows) {
                if (row == null) {
                    continue;
                }
                String status = row.getDistributionStatus();
                if (StringUtils.isNotBlank(status)) {
                    statuses.add(status.trim());
                }
            }
        }
        if (statuses.isEmpty()) {
            statuses.add(STATUS_NONE);
        }
        return statuses;
    }

    private static boolean isMisapplied(ChecklistRecordType type) {
        return type == ChecklistRecordType.MISAPPLIED_NAME
                || type == ChecklistRecordType.PRO_PARTE_MISAPPLIED_NAME
                || type == ChecklistRecordType.PARTIAL_MISAPPLIED_NAME;
    }

    private static boolean isProParte(ChecklistRecordType type) {
        return type == ChecklistRecordType.PRO_PARTE_SYNONYM
                || type == ChecklistRecordType.PARTIAL_SYNONYM;
    }

    private enum StatKind {
        ACCEPTED, SYNONYM, MISAPPLIED, PRO_PARTE
    }

    private enum StatColumn {
        ACCEPTED("Accepted taxa") {
            @Override
            int value(Totals totals) {
                return totals.accepted;
            }
        },
        SYNONYMS("Synonyms") {
            @Override
            int value(Totals totals) {
                return totals.synonyms;
            }
        },
        PRO_PARTE("Pro parte synonyms") {
            @Override
            int value(Totals totals) {
                return totals.proParte;
            }
        },
        MISAPPLICATIONS("Misapplied names") {
            @Override
            int value(Totals totals) {
                return totals.misapplied;
            }
        };

        private final String header;

        StatColumn(String header) {
            this.header = header;
        }

        abstract int value(Totals totals);
    }

    private static final class Totals {
        private int accepted;
        private int synonyms;
        private int misapplied;
        private int proParte;
        private final Map<RowKey, Totals> byRow = new TreeMap<>();
    }

    private record RowKey(int orderIndex, String rankLabel, String statusLabel)
            implements Comparable<RowKey> {

        private static final RowKey UNKNOWN = new RowKey(Integer.MAX_VALUE, "Unknown", null);

        private static RowKey from(ChecklistRow row, String statusLabel) {
            if (row == null) {
                return new RowKey(UNKNOWN.orderIndex, UNKNOWN.rankLabel, statusLabel);
            }
            String label = StringUtils.isNotBlank(row.getRank()) ? row.getRank().trim() : "Unknown";
            Integer order = row.getRankOrderIndex();
            return new RowKey(order != null ? order : Integer.MAX_VALUE, label, statusLabel);
        }

        private static RowKey total(boolean byStatus) {
            return new RowKey(Integer.MAX_VALUE - 1, "Total", byStatus ? "" : null);
        }

        @Override
        public int compareTo(RowKey other) {
            if ("Total".equals(this.rankLabel) && !"Total".equals(other.rankLabel)) {
                return 1;
            }
            if (!"Total".equals(this.rankLabel) && "Total".equals(other.rankLabel)) {
                return -1;
            }
            int byOrder = Integer.compare(this.orderIndex, other.orderIndex);
            if (byOrder != 0) {
                return byOrder;
            }
            int byRank = String.CASE_INSENSITIVE_ORDER.compare(this.rankLabel, other.rankLabel);
            if (byRank != 0) {
                return byRank;
            }
            String a = this.statusLabel == null ? "" : this.statusLabel;
            String b = other.statusLabel == null ? "" : other.statusLabel;
            return String.CASE_INSENSITIVE_ORDER.compare(a, b);
        }
    }
}
