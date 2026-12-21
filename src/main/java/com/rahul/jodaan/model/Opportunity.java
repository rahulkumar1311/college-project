package com.rahul.jodaan.model;

import com.rahul.jodaan.util.DateFormatter;

import java.util.ArrayList;
import java.util.List;

/**
 * Represents an opportunity (internship, hackathon, scholarship, workshop, etc.).
 */
public class Opportunity {
    private int id;
    private String title;
    private String organization;
    private String type; // Internship, Hackathon, Scholarship, Research, Competition, Workshop, Govt Scheme
    private String description;
    private String hinglishSummary;
    private String eligibleBranches; // Comma-separated or "ALL"
    private int minYear;
    private int maxYear;
    private String deadline; // yyyy-MM-dd
    private String location;
    private boolean remote;
    private double feeAmount;
    private String contactEmail;
    private String sourceUrl;
    private int createdBy;

    private List<String> requiredSkills = new ArrayList<>();
    private String applicationStatus; // NONE, SAVED, APPLIED
    private String imageTheme;
    private String imageAssetPath;
    private String posterImageUrl;
    private String logoImageUrl;
    private String logoImagePath;
    private String organizationInitials;
    private String imageAttribution;
    private String stipendOrPrize;
    private String sourceName;
    private String lastImportedAt;
    private boolean dataVerified;
    private String externalId;
    private String applyUrl;
    private String mode = "UNKNOWN"; // REMOTE, ONSITE, HYBRID, ONLINE, UNKNOWN
    private double stipendMin;
    private double stipendMax;
    private String currency = "INR";
    private String salaryText;
    private String prizeText;
    private String postedAt;
    private String startAt;
    private String endAt;
    private int expMinYears;
    private int expMaxYears;
    private String employmentType;
    private String rawPayloadHash;
    private String firstSeenAt;
    private String lastSeenAt;
    private String lastFetchedAt;
    private String status = "ACTIVE"; // ACTIVE, EXPIRED, REMOVED, PENDING_REVIEW
    private boolean live;
    private String alsoFoundOn;
    private String eligibilityStatus = "UNKNOWN"; // ELIGIBLE, PARTIALLY_ELIGIBLE, NOT_ELIGIBLE, UNKNOWN

    public Opportunity() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getOrganization() { return organization; }
    public void setOrganization(String organization) { this.organization = organization; }

    public String getType() { return type; }
    public void setType(String type) { this.type = type; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public String getHinglishSummary() { return hinglishSummary; }
    public void setHinglishSummary(String hinglishSummary) { this.hinglishSummary = hinglishSummary; }

    public String getEligibleBranches() { return eligibleBranches; }
    public void setEligibleBranches(String eligibleBranches) { this.eligibleBranches = eligibleBranches; }

    public int getMinYear() { return minYear; }
    public void setMinYear(int minYear) { this.minYear = minYear; }

    public int getMaxYear() { return maxYear; }
    public void setMaxYear(int maxYear) { this.maxYear = maxYear; }

    public String getDeadline() { return deadline; }
    public void setDeadline(String deadline) { this.deadline = deadline; }

    public boolean isClosed() {
        return "EXPIRED".equalsIgnoreCase(status) || "REMOVED".equalsIgnoreCase(status)
                || DateFormatter.daysUntil(deadline) < 0;
    }

    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }

    public boolean isRemote() { return remote; }
    public void setRemote(boolean remote) { this.remote = remote; }

    public double getFeeAmount() { return feeAmount; }
    public void setFeeAmount(double feeAmount) { this.feeAmount = feeAmount; }

    public String getContactEmail() { return contactEmail; }
    public void setContactEmail(String contactEmail) { this.contactEmail = contactEmail; }

    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }

    public int getCreatedBy() { return createdBy; }
    public void setCreatedBy(int createdBy) { this.createdBy = createdBy; }

    public List<String> getRequiredSkills() { return requiredSkills; }
    public void setRequiredSkills(List<String> requiredSkills) { this.requiredSkills = requiredSkills; }

    public String getApplicationStatus() { return applicationStatus; }
    public void setApplicationStatus(String applicationStatus) { this.applicationStatus = applicationStatus; }

    public String getImageTheme() { return imageTheme; }
    public void setImageTheme(String imageTheme) { this.imageTheme = imageTheme; }

    public String getImageAssetPath() { return imageAssetPath; }
    public void setImageAssetPath(String imageAssetPath) { this.imageAssetPath = imageAssetPath; }

    public String getPosterImagePath() { return imageAssetPath; }
    public void setPosterImagePath(String posterImagePath) { this.imageAssetPath = posterImagePath; }

    public String getPosterImageUrl() { return posterImageUrl; }
    public void setPosterImageUrl(String posterImageUrl) { this.posterImageUrl = posterImageUrl; }

    public String getLogoImageUrl() { return logoImageUrl; }
    public void setLogoImageUrl(String logoImageUrl) { this.logoImageUrl = logoImageUrl; }

    public String getLogoImagePath() { return logoImagePath; }
    public void setLogoImagePath(String logoImagePath) { this.logoImagePath = logoImagePath; }

    public String getOrganizationInitials() { return organizationInitials; }
    public void setOrganizationInitials(String organizationInitials) { this.organizationInitials = organizationInitials; }

    public String getImageAttribution() { return imageAttribution; }
    public void setImageAttribution(String imageAttribution) { this.imageAttribution = imageAttribution; }

    public String getStipendOrPrize() { return stipendOrPrize; }
    public void setStipendOrPrize(String stipendOrPrize) { this.stipendOrPrize = stipendOrPrize; }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    public String getLastImportedAt() { return lastImportedAt; }
    public void setLastImportedAt(String lastImportedAt) { this.lastImportedAt = lastImportedAt; }

    public boolean isDataVerified() { return dataVerified; }
    public void setDataVerified(boolean dataVerified) { this.dataVerified = dataVerified; }

    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }

    public String getApplyUrl() { return applyUrl; }
    public void setApplyUrl(String applyUrl) { this.applyUrl = applyUrl; }

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }

    public double getStipendMin() { return stipendMin; }
    public void setStipendMin(double stipendMin) { this.stipendMin = stipendMin; }

    public double getStipendMax() { return stipendMax; }
    public void setStipendMax(double stipendMax) { this.stipendMax = stipendMax; }

    public String getCurrency() { return currency; }
    public void setCurrency(String currency) { this.currency = currency; }

    public String getSalaryText() { return salaryText; }
    public void setSalaryText(String salaryText) { this.salaryText = salaryText; }

    public String getPrizeText() { return prizeText; }
    public void setPrizeText(String prizeText) { this.prizeText = prizeText; }

    public String getPostedAt() { return postedAt; }
    public void setPostedAt(String postedAt) { this.postedAt = postedAt; }

    public String getStartAt() { return startAt; }
    public void setStartAt(String startAt) { this.startAt = startAt; }

    public String getEndAt() { return endAt; }
    public void setEndAt(String endAt) { this.endAt = endAt; }

    public int getExpMinYears() { return expMinYears; }
    public void setExpMinYears(int expMinYears) { this.expMinYears = expMinYears; }

    public int getExpMaxYears() { return expMaxYears; }
    public void setExpMaxYears(int expMaxYears) { this.expMaxYears = expMaxYears; }

    public String getEmploymentType() { return employmentType; }
    public void setEmploymentType(String employmentType) { this.employmentType = employmentType; }

    public String getRawPayloadHash() { return rawPayloadHash; }
    public void setRawPayloadHash(String rawPayloadHash) { this.rawPayloadHash = rawPayloadHash; }

    public String getFirstSeenAt() { return firstSeenAt; }
    public void setFirstSeenAt(String firstSeenAt) { this.firstSeenAt = firstSeenAt; }

    public String getLastSeenAt() { return lastSeenAt; }
    public void setLastSeenAt(String lastSeenAt) { this.lastSeenAt = lastSeenAt; }

    public String getLastFetchedAt() { return lastFetchedAt; }
    public void setLastFetchedAt(String lastFetchedAt) { this.lastFetchedAt = lastFetchedAt; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public boolean isLive() { return live; }
    public void setLive(boolean live) { this.live = live; }

    public String getAlsoFoundOn() { return alsoFoundOn; }
    public void setAlsoFoundOn(String alsoFoundOn) { this.alsoFoundOn = alsoFoundOn; }

    public String getEligibilityStatus() { return eligibilityStatus; }
    public void setEligibilityStatus(String eligibilityStatus) { this.eligibilityStatus = eligibilityStatus; }
}
