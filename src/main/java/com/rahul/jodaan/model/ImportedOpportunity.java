package com.rahul.jodaan.model;

/**
 * Represents an opportunity imported from a CSV/JSON file or sample snapshot feed.
 */
public class ImportedOpportunity {
    private int id;
    private int sourceId;
    private String sourceName;
    private String sourceTrustLevel;
    private String externalId;
    private String title;
    private String organization;
    private String type;
    private String description;
    private String skills;
    private String eligibleBranches;
    private int minYear;
    private int maxYear;
    private String location;
    private boolean remote;
    private double stipendAmount;
    private double feeAmount;
    private String deadline;
    private String postedDate;
    private int applicantsCount;
    private String sourceUrl;
    private String importedAt;
    private String duplicateGroupId;
    private boolean primary;
    private String alsoFoundOn;
    private String posterImageUrl;
    private String posterImagePath;
    private String logoImageUrl;
    private String logoImagePath;
    private String imageTheme;
    private String organizationInitials;
    private String imageAttribution;

    public ImportedOpportunity() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getSourceId() { return sourceId; }
    public void setSourceId(int sourceId) { this.sourceId = sourceId; }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    public String getSourceTrustLevel() { return sourceTrustLevel; }
    public void setSourceTrustLevel(String sourceTrustLevel) { this.sourceTrustLevel = sourceTrustLevel; }

    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getOrganization() { return organization; }
    public void setOrganization(String organization) { this.organization = organization; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getSkills() { return skills; }
    public void setSkills(String skills) { this.skills = skills; }

    public String getEligibleBranches() { return eligibleBranches; }
    public void setEligibleBranches(String eligibleBranches) { this.eligibleBranches = eligibleBranches; }

    public int getMinYear() { return minYear; }
    public void setMinYear(int minYear) { this.minYear = minYear; }

    public int getMaxYear() { return maxYear; }
    public void setMaxYear(int maxYear) { this.maxYear = maxYear; }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public boolean isRemote() { return remote; }
    public void setRemote(boolean remote) { this.remote = remote; }

    public double getStipendAmount() { return stipendAmount; }
    public void setStipendAmount(double stipendAmount) { this.stipendAmount = stipendAmount; }

    public double getFeeAmount() { return feeAmount; }
    public void setFeeAmount(double feeAmount) { this.feeAmount = feeAmount; }

    public String getDeadline() { return deadline; }
    public void setDeadline(String deadline) { this.deadline = deadline; }

    public String getPostedDate() { return postedDate; }
    public void setPostedDate(String postedDate) { this.postedDate = postedDate; }

    public int getApplicantsCount() { return applicantsCount; }
    public void setApplicantsCount(int applicantsCount) { this.applicantsCount = applicantsCount; }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }

    public String getImportedAt() { return importedAt; }
    public void setImportedAt(String importedAt) { this.importedAt = importedAt; }

    public String getDuplicateGroupId() { return duplicateGroupId; }
    public void setDuplicateGroupId(String duplicateGroupId) { this.duplicateGroupId = duplicateGroupId; }

    public boolean isPrimary() { return primary; }
    public void setPrimary(boolean primary) { this.primary = primary; }

    public String getAlsoFoundOn() { return alsoFoundOn; }
    public void setAlsoFoundOn(String alsoFoundOn) { this.alsoFoundOn = alsoFoundOn; }

    public String getPosterImageUrl() { return posterImageUrl; }
    public void setPosterImageUrl(String posterImageUrl) { this.posterImageUrl = posterImageUrl; }

    public String getPosterImagePath() { return posterImagePath; }
    public void setPosterImagePath(String posterImagePath) { this.posterImagePath = posterImagePath; }

    public String getLogoImageUrl() { return logoImageUrl; }
    public void setLogoImageUrl(String logoImageUrl) { this.logoImageUrl = logoImageUrl; }

    public String getLogoImagePath() { return logoImagePath; }
    public void setLogoImagePath(String logoImagePath) { this.logoImagePath = logoImagePath; }

    public String getImageTheme() { return imageTheme; }
    public void setImageTheme(String imageTheme) { this.imageTheme = imageTheme; }

    public String getOrganizationInitials() { return organizationInitials; }
    public void setOrganizationInitials(String organizationInitials) { this.organizationInitials = organizationInitials; }

    public String getImageAttribution() { return imageAttribution; }
    public void setImageAttribution(String imageAttribution) { this.imageAttribution = imageAttribution; }
}
