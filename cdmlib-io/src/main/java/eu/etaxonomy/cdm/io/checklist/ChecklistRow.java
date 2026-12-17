/**
* Copyright (C) 2026 EDIT
* European Distributed Institute of Taxonomy
* http://www.e-taxonomy.eu
*
* The contents of this file are subject to the Mozilla Public License Version 1.1
* See LICENSE.TXT at the top of this package for the full license terms.
*/
package eu.etaxonomy.cdm.io.checklist;

import java.util.UUID;

/**
 * One checklist export row (accepted taxon, synonym or related name).
 *
 * @author muellera
 * @since 14.12.2026
 */
public class ChecklistRow {

    private UUID taxonUuid;
    private UUID nameUuid;
    private String fullName;
    private String nameCache;
    private String authorship;
    private String nameWithReference;
    private String taxonSecReference;
    private String family;
    private String genus;
    private String rank;
    /** Rank order for statistics sorting; set whenever the name has a rank. */
    private Integer rankOrderIndex;
    private String treeIndex;
    private String area;
    private String distributionStatus;
    private String filteredAreaStatus;
    private ChecklistRecordType recordType;
    private UUID acceptedTaxonUuid;
    private String acceptedTaxonName;
    private String taxonStatus;
    private String placementStatus;
    private String placementStatusComment;
    private String revisionStatus;
    private String nomenclaturalReference;
    private String nomenclaturalStatus;
    private Boolean hybrid;
    private Boolean hybridFormula;
    private Boolean hybridName;
    /** {@code true} when the taxon/synonym is unpublished. */
    private Boolean unpublished;

    public UUID getTaxonUuid() {
        return taxonUuid;
    }

    public void setTaxonUuid(UUID taxonUuid) {
        this.taxonUuid = taxonUuid;
    }

    public UUID getNameUuid() {
        return nameUuid;
    }

    public void setNameUuid(UUID nameUuid) {
        this.nameUuid = nameUuid;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getNameCache() {
        return nameCache;
    }

    public void setNameCache(String nameCache) {
        this.nameCache = nameCache;
    }

    public String getAuthorship() {
        return authorship;
    }

    public void setAuthorship(String authorship) {
        this.authorship = authorship;
    }

    public String getNameWithReference() {
        return nameWithReference;
    }

    public void setNameWithReference(String nameWithReference) {
        this.nameWithReference = nameWithReference;
    }

    public String getTaxonSecReference() {
        return taxonSecReference;
    }

    public void setTaxonSecReference(String taxonSecReference) {
        this.taxonSecReference = taxonSecReference;
    }

    public String getFamily() {
        return family;
    }

    public void setFamily(String family) {
        this.family = family;
    }

    public String getGenus() {
        return genus;
    }

    public void setGenus(String genus) {
        this.genus = genus;
    }

    public String getRank() {
        return rank;
    }

    public void setRank(String rank) {
        this.rank = rank;
    }

    public Integer getRankOrderIndex() {
        return rankOrderIndex;
    }

    public void setRankOrderIndex(Integer rankOrderIndex) {
        this.rankOrderIndex = rankOrderIndex;
    }

    public String getTreeIndex() {
        return treeIndex;
    }

    public void setTreeIndex(String treeIndex) {
        this.treeIndex = treeIndex;
    }

    public String getArea() {
        return area;
    }

    public void setArea(String area) {
        this.area = area;
    }

    public String getDistributionStatus() {
        return distributionStatus;
    }

    public void setDistributionStatus(String distributionStatus) {
        this.distributionStatus = distributionStatus;
    }

    public String getFilteredAreaStatus() {
        return filteredAreaStatus;
    }

    public void setFilteredAreaStatus(String filteredAreaStatus) {
        this.filteredAreaStatus = filteredAreaStatus;
    }

    public ChecklistRecordType getRecordType() {
        return recordType;
    }

    public void setRecordType(ChecklistRecordType recordType) {
        this.recordType = recordType;
    }

    public UUID getAcceptedTaxonUuid() {
        return acceptedTaxonUuid;
    }

    public void setAcceptedTaxonUuid(UUID acceptedTaxonUuid) {
        this.acceptedTaxonUuid = acceptedTaxonUuid;
    }

    public String getAcceptedTaxonName() {
        return acceptedTaxonName;
    }

    public void setAcceptedTaxonName(String acceptedTaxonName) {
        this.acceptedTaxonName = acceptedTaxonName;
    }

    public String getTaxonStatus() {
        return taxonStatus;
    }

    public void setTaxonStatus(String taxonStatus) {
        this.taxonStatus = taxonStatus;
    }

    public String getPlacementStatus() {
        return placementStatus;
    }

    public void setPlacementStatus(String placementStatus) {
        this.placementStatus = placementStatus;
    }

    public String getPlacementStatusComment() {
        return placementStatusComment;
    }

    public void setPlacementStatusComment(String placementStatusComment) {
        this.placementStatusComment = placementStatusComment;
    }

    public String getRevisionStatus() {
        return revisionStatus;
    }

    public void setRevisionStatus(String revisionStatus) {
        this.revisionStatus = revisionStatus;
    }

    public String getNomenclaturalReference() {
        return nomenclaturalReference;
    }

    public void setNomenclaturalReference(String nomenclaturalReference) {
        this.nomenclaturalReference = nomenclaturalReference;
    }

    public String getNomenclaturalStatus() {
        return nomenclaturalStatus;
    }

    public void setNomenclaturalStatus(String nomenclaturalStatus) {
        this.nomenclaturalStatus = nomenclaturalStatus;
    }

    public Boolean getHybrid() {
        return hybrid;
    }

    public void setHybrid(Boolean hybrid) {
        this.hybrid = hybrid;
    }

    public Boolean getHybridFormula() {
        return hybridFormula;
    }

    public void setHybridFormula(Boolean hybridFormula) {
        this.hybridFormula = hybridFormula;
    }

    public Boolean getHybridName() {
        return hybridName;
    }

    public void setHybridName(Boolean hybridName) {
        this.hybridName = hybridName;
    }

    public Boolean getUnpublished() {
        return unpublished;
    }

    public void setUnpublished(Boolean unpublished) {
        this.unpublished = unpublished;
    }
}
