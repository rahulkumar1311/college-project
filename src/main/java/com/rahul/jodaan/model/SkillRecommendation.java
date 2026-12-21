package com.rahul.jodaan.model;

/**
 * Represents a recommended next skill with opportunity impact, mentor/resource availability, and explanation.
 */
public class SkillRecommendation {
    private String skill;
    private int newlyMatchedCount;
    private int partialMatchCount;
    private String earliestDeadline;
    private int mentorCount;
    private int resourceCount;
    private String explanation;

    public SkillRecommendation() {}

    public SkillRecommendation(String skill, int newlyMatchedCount, int partialMatchCount,
                               String earliestDeadline, int mentorCount, int resourceCount, String explanation) {
        this.skill = skill;
        this.newlyMatchedCount = newlyMatchedCount;
        this.partialMatchCount = partialMatchCount;
        this.earliestDeadline = earliestDeadline;
        this.mentorCount = mentorCount;
        this.resourceCount = resourceCount;
        this.explanation = explanation;
    }

    public String getSkill() { return skill; }
    public void setSkill(String skill) { this.skill = skill; }

    public int getNewlyMatchedCount() { return newlyMatchedCount; }
    public void setNewlyMatchedCount(int newlyMatchedCount) { this.newlyMatchedCount = newlyMatchedCount; }

    public int getPartialMatchCount() { return partialMatchCount; }
    public void setPartialMatchCount(int partialMatchCount) { this.partialMatchCount = partialMatchCount; }

    public String getEarliestDeadline() { return earliestDeadline; }
    public void setEarliestDeadline(String earliestDeadline) { this.earliestDeadline = earliestDeadline; }

    public int getMentorCount() { return mentorCount; }
    public void setMentorCount(int mentorCount) { this.mentorCount = mentorCount; }

    public int getResourceCount() { return resourceCount; }
    public void setResourceCount(int resourceCount) { this.resourceCount = resourceCount; }

    public String getExplanation() { return explanation; }
    public void setExplanation(String explanation) { this.explanation = explanation; }
}
