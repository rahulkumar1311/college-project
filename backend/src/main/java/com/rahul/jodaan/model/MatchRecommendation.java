package com.rahul.jodaan.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Transparent recommendation wrapper with explainable score, reasons, and skill gaps.
 */
public class MatchRecommendation {
    private int targetId;
    private String title;
    private String subtitle;
    private String category; // OPPORTUNITY, MENTOR, TEAMMATE
    private int matchScore; // 0 - 100
    private boolean eligible = true;
    private List<String> reasons = new ArrayList<>();
    private List<String> missingSkills = new ArrayList<>();

    // Optional references for UI binding
    private Opportunity opportunity;
    private Mentor mentor;
    private StudentProfile teammate;

    public MatchRecommendation() {}

    public MatchRecommendation(int targetId, String title, String subtitle, String category, int matchScore) {
        this.targetId = targetId;
        this.title = title;
        this.subtitle = subtitle;
        this.category = category;
        this.matchScore = matchScore;
    }

    public int getTargetId() { return targetId; }
    public void setTargetId(int targetId) { this.targetId = targetId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getSubtitle() { return subtitle; }
    public void setSubtitle(String subtitle) { this.subtitle = subtitle; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public int getMatchScore() { return matchScore; }
    public void setMatchScore(int matchScore) { this.matchScore = matchScore; }

    public boolean isEligible() { return eligible; }
    public void setEligible(boolean eligible) { this.eligible = eligible; }

    public List<String> getReasons() { return reasons; }
    public void setReasons(List<String> reasons) { this.reasons = reasons; }

    public List<String> getMissingSkills() { return missingSkills; }
    public void setMissingSkills(List<String> missingSkills) { this.missingSkills = missingSkills; }

    public Opportunity getOpportunity() { return opportunity; }
    public void setOpportunity(Opportunity opportunity) { this.opportunity = opportunity; }

    public Mentor getMentor() { return mentor; }
    public void setMentor(Mentor mentor) { this.mentor = mentor; }

    public StudentProfile getTeammate() { return teammate; }
    public void setTeammate(StudentProfile teammate) { this.teammate = teammate; }
}
