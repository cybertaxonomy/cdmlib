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
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import eu.etaxonomy.cdm.format.reference.NomenclaturalSourceFormatter;
import eu.etaxonomy.cdm.format.reference.OriginalSourceFormatter;
import eu.etaxonomy.cdm.hibernate.HibernateProxyHelper;
import eu.etaxonomy.cdm.model.common.Language;
import eu.etaxonomy.cdm.model.common.RevisionStatusInfo;
import eu.etaxonomy.cdm.model.description.DescriptionElementBase;
import eu.etaxonomy.cdm.model.description.Distribution;
import eu.etaxonomy.cdm.model.description.Feature;
import eu.etaxonomy.cdm.model.description.PresenceAbsenceTerm;
import eu.etaxonomy.cdm.model.description.TaxonDescription;
import eu.etaxonomy.cdm.model.location.NamedArea;
import eu.etaxonomy.cdm.model.name.NomenclaturalStatus;
import eu.etaxonomy.cdm.model.name.Rank;
import eu.etaxonomy.cdm.model.name.TaxonName;
import eu.etaxonomy.cdm.model.taxon.Synonym;
import eu.etaxonomy.cdm.model.taxon.Taxon;
import eu.etaxonomy.cdm.model.taxon.TaxonBase;
import eu.etaxonomy.cdm.model.taxon.TaxonNode;
import eu.etaxonomy.cdm.model.taxon.TaxonNodeStatus;
import eu.etaxonomy.cdm.model.taxon.TaxonRelationship;
import eu.etaxonomy.cdm.model.taxon.TaxonRelationshipType;
import eu.etaxonomy.cdm.model.taxon.TaxonStatus;

/**
 * Maps CDM taxa / synonyms / related names to {@link ChecklistRow}s.
 *
 * @author muellera
 * @since 14.12.2026
 */
@Component
public class ChecklistRowFactory {

    public ChecklistRow createAcceptedRow(TaxonNode node, ChecklistExportConfigurator config) {
        if (node == null || node.getTaxon() == null) {
            return null;
        }
        Taxon taxon = node.getTaxon();
        ChecklistRow row = createBaseRow(taxon, ChecklistRecordType.ACCEPTED, null, config);
        if (config.isIncludeTreeIndex()) {
            row.setTreeIndex(node.treeIndex() == null ? "" : node.treeIndex());
        }
        if (config.isIncludePlacementStatus()) {
            TaxonNodeStatus status = node.getStatus();
            row.setPlacementStatus(status == null ? "" : status.getLabel());
            String note = node.preferredPlacementNote(Language.DEFAULT());
            row.setPlacementStatusComment(note == null ? "" : note);
        }
        if (config.isIncludeFilteredAreaStatus()) {
            UUID areaUuid = config.getSingleAreaFilterUuid();
            PresenceAbsenceTerm status = highestStatusForArea(taxon, areaUuid, config);
            row.setFilteredAreaStatus(status == null ? "" : status.getLabel());
        }
        return row;
    }

    public List<ChecklistRow> createSynonymRows(Taxon accepted, ChecklistExportConfigurator config) {
        List<ChecklistRow> rows = new ArrayList<>();
        if (accepted == null || !config.isDoSynonyms()) {
            return rows;
        }
        List<Synonym> synonyms = new ArrayList<>(accepted.getSynonyms());
        synonyms.sort(Comparator.comparing(this::taxonBaseSortKey, String.CASE_INSENSITIVE_ORDER));
        for (Synonym synonym : synonyms) {
            if (isUnpublished(config, synonym)) {
                continue;
            }
            rows.add(createBaseRow(synonym, ChecklistRecordType.SYNONYM, accepted, config));
        }
        return rows;
    }

    /**
     * One row per area for the taxon, with the highest {@link PresenceAbsenceTerm}
     * status aggregated across all (non-computed) distribution facts.
     */
    public List<ChecklistRow> createDistributionRows(Taxon taxon, ChecklistExportConfigurator config) {
        List<ChecklistRow> rows = new ArrayList<>();
        if (taxon == null || !config.isIncludeDistributions()) {
            return rows;
        }

        Map<UUID, PresenceAbsenceTerm> bestStatusByArea = new LinkedHashMap<>();
        Map<UUID, NamedArea> areaByUuid = new LinkedHashMap<>();
        collectHighestStatusByArea(taxon, config, bestStatusByArea, areaByUuid);

        String fullName = fullNameOf(taxon);
        List<UUID> areaUuids = new ArrayList<>(bestStatusByArea.keySet());
        areaUuids.sort(Comparator.comparing(uuid -> areaLabel(areaByUuid.get(uuid)),
                String.CASE_INSENSITIVE_ORDER));

        for (UUID areaUuid : areaUuids) {
            ChecklistRow row = new ChecklistRow();
            row.setTaxonUuid(taxon.getUuid());
            row.setFullName(fullName);
            row.setArea(areaLabel(areaByUuid.get(areaUuid)));
            PresenceAbsenceTerm status = bestStatusByArea.get(areaUuid);
            row.setDistributionStatus(status == null ? "" : status.getLabel());
            rows.add(row);
        }
        return rows;
    }

    /**
     * Highest aggregated presence/absence status for one area (same rules as distribution table).
     */
    public PresenceAbsenceTerm highestStatusForArea(Taxon taxon, UUID areaUuid,
            ChecklistExportConfigurator config) {
        if (taxon == null || areaUuid == null) {
            return null;
        }
        Map<UUID, PresenceAbsenceTerm> bestStatusByArea = new LinkedHashMap<>();
        collectHighestStatusByArea(taxon, config, bestStatusByArea, null);
        return bestStatusByArea.get(areaUuid);
    }

    private void collectHighestStatusByArea(Taxon taxon, ChecklistExportConfigurator config,
            Map<UUID, PresenceAbsenceTerm> bestStatusByArea, Map<UUID, NamedArea> areaByUuid) {
        for (TaxonDescription description : taxon.getDescriptions()) {
            if (description == null || description.isImageGallery()) {
                continue;
            }
            if (description.isComputed() && !config.isIncludeComputedDistributions()) {
                continue;
            }
            if (!(description.isPublish() || config.isIncludeUnpublishedDistributions())) {
                continue;
            }
            for (DescriptionElementBase element : description.getElements()) {
                element = HibernateProxyHelper.deproxy(element, DescriptionElementBase.class);
                if (!(element instanceof Distribution)) {
                    continue;
                }
                if (element.getFeature() != null && !Feature.DISTRIBUTION().equals(element.getFeature())) {
                    continue;
                }
                Distribution distribution = (Distribution) element;
                NamedArea area = HibernateProxyHelper.deproxy(distribution.getArea(), NamedArea.class);
                PresenceAbsenceTerm status = HibernateProxyHelper.deproxy(distribution.getStatus(),
                        PresenceAbsenceTerm.class);
                if (area == null || area.getUuid() == null || status == null || status.getUuid() == null) {
                    continue;
                }
                if (!config.isDistributionAreaAllowed(area.getUuid())
                        || !config.isDistributionStatusAllowed(status.getUuid())) {
                    continue;
                }
                UUID areaUuid = area.getUuid();
                if (areaByUuid != null) {
                    areaByUuid.putIfAbsent(areaUuid, area);
                }
                PresenceAbsenceTerm current = bestStatusByArea.get(areaUuid);
                if (current == null || status.compareTo(current) > 0) {
                    bestStatusByArea.put(areaUuid, status);
                }
            }
        }
    }

    public List<ChecklistRow> createRelatedNameRows(Taxon accepted, ChecklistExportConfigurator config) {
        List<ChecklistRow> rows = new ArrayList<>();
        if (accepted == null || !config.exportsRelatedNames()) {
            return rows;
        }
        List<TaxonRelationship> relations = new ArrayList<>(accepted.getRelationsToThisTaxon());
        relations.sort(Comparator.comparing(rel -> taxonBaseSortKey(rel.getFromTaxon()),
                String.CASE_INSENSITIVE_ORDER));
        for (TaxonRelationship rel : relations) {
            TaxonRelationshipType type = rel.getType();
            ChecklistRecordType recordType = ChecklistRecordType.fromRelationshipType(type);
            if (recordType == null || !recordType.isRelatedName()) {
                continue;
            }
            if (recordType == ChecklistRecordType.MISAPPLIED_NAME
                    || recordType == ChecklistRecordType.PRO_PARTE_MISAPPLIED_NAME
                    || recordType == ChecklistRecordType.PARTIAL_MISAPPLIED_NAME) {
                if (!config.isIncludeMisappliedNames()) {
                    continue;
                }
            } else if (!config.isIncludeProParteSynonyms()) {
                continue;
            }
            Taxon fromTaxon = rel.getFromTaxon();
            if (fromTaxon == null || isUnpublished(config, fromTaxon)) {
                continue;
            }
            rows.add(createBaseRow(fromTaxon, recordType, accepted, config));
        }
        return rows;
    }

    private boolean isUnpublished(ChecklistExportConfigurator config, Synonym synonym) {
        return !(synonym.isPublish() || config.getTaxonNodeFilter().isIncludeUnpublished());
    }

    private boolean isUnpublished(ChecklistExportConfigurator config, Taxon taxon) {
        return !(taxon.isPublish() || config.getTaxonNodeFilter().isIncludeUnpublished());
    }

    private ChecklistRow createBaseRow(TaxonBase taxonBase, ChecklistRecordType recordType,
            Taxon acceptedTaxon, ChecklistExportConfigurator config) {
        ChecklistRow row = new ChecklistRow();
        row.setTaxonUuid(taxonBase.getUuid());
        row.setRecordType(recordType);
        if (acceptedTaxon != null) {
            row.setAcceptedTaxonUuid(acceptedTaxon.getUuid());
            if (config.isIncludeAcceptedTaxonName()) {
                row.setAcceptedTaxonName(fullNameOf(acceptedTaxon));
            }
        }

        TaxonName name = taxonBase.getName();
        if (name != null) {
            row.setFullName(name.getTitleCache());
            if (config.isIncludeNameUuid()) {
                row.setNameUuid(name.getUuid());
            }
            Rank rank = name.getRank();
            if (rank != null) {
                row.setRankOrderIndex(rank.getOrderIndex());
                // Always store label for statistics; RANK column still gated by config.
                row.setRank(rank.getLabel());
            } else if (config.isIncludeRank()) {
                row.setRank("");
            }
            if (config.isIncludeNameCache()) {
                row.setNameCache(name.getNameCache());
            }
            if (config.isIncludeAuthorship()) {
                row.setAuthorship(name.getAuthorshipCache());
            }
            if (config.isIncludeNameWithReference()) {
                row.setNameWithReference(name.getFullTitleCache());
            }
            if (config.isIncludeNomenclaturalReference()) {
                String formatted = NomenclaturalSourceFormatter.INSTANCE()
                        .format(name.getNomenclaturalSource());
                row.setNomenclaturalReference(formatted == null ? "" : formatted);
            }
            if (config.isIncludeNomenclaturalStatus()) {
                row.setNomenclaturalStatus(formatNomenclaturalStatus(name.getStatus()));
            }
            if (config.isIncludeHybridInfo()) {
                row.setHybrid(Boolean.valueOf(name.isHybrid()));
                row.setHybridFormula(Boolean.valueOf(name.isHybridFormula()));
                row.setHybridName(Boolean.valueOf(name.isHybridName()));
            }
        } else {
            row.setFullName(taxonBase.getTitleCache());
        }

        if (config.isIncludeTaxonSecReference()) {
            String sec = OriginalSourceFormatter.INSTANCE.format(taxonBase.getSecSource());
            row.setTaxonSecReference(sec == null ? "" : sec);
        }
        if (config.isIncludeTaxonStatus()) {
            TaxonStatus status = taxonBase.getTaxonStatus();
            row.setTaxonStatus(status == null ? "" : status.getLabel());
        }
        if (config.isIncludeUnpublished()) {
            row.setUnpublished(Boolean.valueOf(!taxonBase.isPublish()));
        }
        if (config.isIncludeRevisionStatus() && taxonBase instanceof Taxon) {
            RevisionStatusInfo info = ((Taxon) taxonBase).getRevisionStatus();
            if (info != null && info.getStatus() != null) {
                row.setRevisionStatus(info.getStatus().getTitleCache());
            } else {
                row.setRevisionStatus("");
            }
        }
        return row;
    }

    private String formatNomenclaturalStatus(Set<NomenclaturalStatus> statusSet) {
        if (statusSet == null || statusSet.isEmpty()) {
            return "";
        }
        return statusSet.stream()
                .sorted(Comparator.comparing(this::nomenclaturalStatusLabel, String.CASE_INSENSITIVE_ORDER))
                .map(this::nomenclaturalStatusLabel)
                .filter(label -> label != null && !label.isEmpty())
                .collect(Collectors.joining(", "));
    }

    private String nomenclaturalStatusLabel(NomenclaturalStatus status) {
        if (status == null || status.getType() == null) {
            return "";
        }
        return status.getType().getTitleCache();
    }

    private String taxonBaseSortKey(TaxonBase taxonBase) {
        if (taxonBase == null) {
            return "";
        }
        if (taxonBase.getName() != null && taxonBase.getName().getTitleCache() != null) {
            return taxonBase.getName().getTitleCache();
        }
        return taxonBase.getTitleCache() == null ? "" : taxonBase.getTitleCache();
    }

    private String fullNameOf(TaxonBase taxonBase) {
        if (taxonBase == null) {
            return "";
        }
        TaxonName name = taxonBase.getName();
        if (name != null && name.getTitleCache() != null) {
            return name.getTitleCache();
        }
        return taxonBase.getTitleCache() == null ? "" : taxonBase.getTitleCache();
    }

    private static String areaLabel(NamedArea area) {
        if (area == null) {
            return "";
        }
        String label = area.getLabel();
        return label == null ? "" : label;
    }
}
