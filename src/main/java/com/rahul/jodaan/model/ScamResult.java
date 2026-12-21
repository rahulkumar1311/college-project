package com.rahul.jodaan.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of a Scam Shield analysis combining Indian scam heuristics and Naive Bayes ML.
 */
public class ScamResult {
    private int id;
    private int userId;
    private String inputText;
    private int riskScore; // 0 to 100
    private String riskLevel; // Low, Medium, High
    private List<String> reasons = new ArrayList<>();
    private double mlFakeProbability; // 0.0 to 1.0
    private String checkedAt;

    public ScamResult() {}

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getInputText() { return inputText; }
    public void setInputText(String inputText) { this.inputText = inputText; }

    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }

    public String getRiskLevel() { return riskLevel; }
    public void setRiskLevel(String riskLevel) { this.riskLevel = riskLevel; }

    public List<String> getReasons() { return reasons; }
    public void setReasons(List<String> reasons) { this.reasons = reasons; }

    public double getMlFakeProbability() { return mlFakeProbability; }
    public void setMlFakeProbability(double mlFakeProbability) { this.mlFakeProbability = mlFakeProbability; }

    public String getCheckedAt() { return checkedAt; }
    public void setCheckedAt(String checkedAt) { this.checkedAt = checkedAt; }
}
