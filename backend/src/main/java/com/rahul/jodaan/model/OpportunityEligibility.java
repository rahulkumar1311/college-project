package com.rahul.jodaan.model;

import java.util.ArrayList;
import java.util.List;

public class OpportunityEligibility {
    private int opportunityId;
    private String eligibleBranches = "UNKNOWN";
    private String eligibleYears = "UNKNOWN";
    private String graduationYears = "UNKNOWN";
    private String degree = "UNKNOWN";
    private Double minCgpa;
    private String requiredSkills = "";
    private String preferredSkills = "";
    private String experienceText = "UNKNOWN";
    private String locationRequirement = "UNKNOWN";
    private String remoteEligibility = "UNKNOWN";
    private String teamSize = "UNKNOWN";
    private String documentsRequired = "UNKNOWN";
    private String feeRequired = "0";
    private double confidenceScore;
    private String extractionMethod = "RULE"; // RULE, API, IMPORT, MANUAL
    private boolean manualOverride;
    private List<EligibilityEvidence> evidenceList = new ArrayList<>();

    public int getOpportunityId() { return opportunityId; }
    public void setOpportunityId(int opportunityId) { this.opportunityId = opportunityId; }
    public String getEligibleBranches() { return eligibleBranches; }
    public void setEligibleBranches(String eligibleBranches) { this.eligibleBranches = eligibleBranches; }
    public String getEligibleYears() { return eligibleYears; }
    public void setEligibleYears(String eligibleYears) { this.eligibleYears = eligibleYears; }
    public String getGraduationYears() { return graduationYears; }
    public void setGraduationYears(String graduationYears) { this.graduationYears = graduationYears; }
    public String getDegree() { return degree; }
    public void setDegree(String degree) { this.degree = degree; }
    public Double getMinCgpa() { return minCgpa; }
    public void setMinCgpa(Double minCgpa) { this.minCgpa = minCgpa; }
    public String getRequiredSkills() { return requiredSkills; }
    public void setRequiredSkills(String requiredSkills) { this.requiredSkills = requiredSkills; }
    public String getPreferredSkills() { return preferredSkills; }
    public void setPreferredSkills(String preferredSkills) { this.preferredSkills = preferredSkills; }
    public String getExperienceText() { return experienceText; }
    public void setExperienceText(String experienceText) { this.experienceText = experienceText; }
    public String getLocationRequirement() { return locationRequirement; }
    public void setLocationRequirement(String locationRequirement) { this.locationRequirement = locationRequirement; }
    public String getRemoteEligibility() { return remoteEligibility; }
    public void setRemoteEligibility(String remoteEligibility) { this.remoteEligibility = remoteEligibility; }
    public String getTeamSize() { return teamSize; }
    public void setTeamSize(String teamSize) { this.teamSize = teamSize; }
    public String getDocumentsRequired() { return documentsRequired; }
    public void setDocumentsRequired(String documentsRequired) { this.documentsRequired = documentsRequired; }
    public String getFeeRequired() { return feeRequired; }
    public void setFeeRequired(String feeRequired) { this.feeRequired = feeRequired; }
    public double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(double confidenceScore) { this.confidenceScore = confidenceScore; }
    public String getExtractionMethod() { return extractionMethod; }
    public void setExtractionMethod(String extractionMethod) { this.extractionMethod = extractionMethod; }
    public boolean isManualOverride() { return manualOverride; }
    public void setManualOverride(boolean manualOverride) { this.manualOverride = manualOverride; }
    public List<EligibilityEvidence> getEvidenceList() { return evidenceList; }
    public void setEvidenceList(List<EligibilityEvidence> evidenceList) { this.evidenceList = evidenceList; }
}
