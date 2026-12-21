package com.rahul.jodaan.model;

import java.util.ArrayList;
import java.util.List;

/**
 * AvsarRank ML prediction output for a student-opportunity pair.
 */
public class AvsarRankPrediction {
    public static final String APPLY_NOW = "APPLY_NOW";
    public static final String CONSIDER = "CONSIDER";
    public static final String SKIP = "SKIP";

    private String priorityClass; // APPLY_NOW, CONSIDER, SKIP
    private int priorityScore;    // 0 - 100
    private boolean scamOverride;
    private int scamRiskScore;
    private List<String> reasons = new ArrayList<>();

    private String sourceName;
    private String sourceTrustLevel;
    private String lastImportedAt;
    private String alsoFoundOn;

    public AvsarRankPrediction() {}

    public String getPriorityClass() { return priorityClass; }
    public void setPriorityClass(String priorityClass) { this.priorityClass = priorityClass; }

    public String getDisplayLabel() {
        return switch (priorityClass) {
            case APPLY_NOW -> "Apply Now";
            case CONSIDER -> "Consider";
            default -> "Skip";
        };
    }

    public int getPriorityScore() { return priorityScore; }
    public void setPriorityScore(int priorityScore) { this.priorityScore = priorityScore; }

    public boolean isScamOverride() { return scamOverride; }
    public void setScamOverride(boolean scamOverride) { this.scamOverride = scamOverride; }

    public int getScamRiskScore() { return scamRiskScore; }
    public void setScamRiskScore(int scamRiskScore) { this.scamRiskScore = scamRiskScore; }

    public List<String> getReasons() { return reasons; }
    public void setReasons(List<String> reasons) { this.reasons = reasons; }

    public String getSourceName() { return sourceName; }
    public void setSourceName(String sourceName) { this.sourceName = sourceName; }

    public String getSourceTrustLevel() { return sourceTrustLevel; }
    public void setSourceTrustLevel(String sourceTrustLevel) { this.sourceTrustLevel = sourceTrustLevel; }

    public String getLastImportedAt() { return lastImportedAt; }
    public void setLastImportedAt(String lastImportedAt) { this.lastImportedAt = lastImportedAt; }

    public String getAlsoFoundOn() { return alsoFoundOn; }
    public void setAlsoFoundOn(String alsoFoundOn) { this.alsoFoundOn = alsoFoundOn; }
}
