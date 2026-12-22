package com.rahul.jodaan.model;

public class EligibilityEvidence {
    private int id;
    private int opportunityId;
    private String fieldName;
    private String extractedValue;
    private double confidence;
    private String evidenceSnippet;
    private String method;

    public EligibilityEvidence() {}

    public EligibilityEvidence(String fieldName, String extractedValue, double confidence, String evidenceSnippet, String method) {
        this.fieldName = fieldName;
        this.extractedValue = extractedValue;
        this.confidence = confidence;
        this.evidenceSnippet = evidenceSnippet;
        this.method = method;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }
    public int getOpportunityId() { return opportunityId; }
    public void setOpportunityId(int opportunityId) { this.opportunityId = opportunityId; }
    public String getFieldName() { return fieldName; }
    public void setFieldName(String fieldName) { this.fieldName = fieldName; }
    public String getExtractedValue() { return extractedValue; }
    public void setExtractedValue(String extractedValue) { this.extractedValue = extractedValue; }
    public double getConfidence() { return confidence; }
    public void setConfidence(double confidence) { this.confidence = confidence; }
    public String getEvidenceSnippet() { return evidenceSnippet; }
    public void setEvidenceSnippet(String evidenceSnippet) { this.evidenceSnippet = evidenceSnippet; }
    public String getMethod() { return method; }
    public void setMethod(String method) { this.method = method; }
}
