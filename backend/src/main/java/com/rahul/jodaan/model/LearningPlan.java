package com.rahul.jodaan.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Persistent student learning plan created from the Avsar Simulator.
 * Never automatically mutates HAVE skills or creates verified achievements.
 */
public class LearningPlan {
    private int id;
    private int userId;
    private String skillName;
    private String startDate;
    private String targetDate;
    private String status; // ACTIVE, PAUSED, COMPLETED
    private int relatedOpportunitiesCount;
    private String notes;
    private String createdAt;
    private String updatedAt;
    private List<LearningMilestone> milestones = new ArrayList<>();

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getUserId() { return userId; }
    public void setUserId(int userId) { this.userId = userId; }

    public String getSkillName() { return skillName; }
    public void setSkillName(String skillName) { this.skillName = skillName; }

    public String getStartDate() { return startDate; }
    public void setStartDate(String startDate) { this.startDate = startDate; }

    public String getTargetDate() { return targetDate; }
    public void setTargetDate(String targetDate) { this.targetDate = targetDate; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public int getRelatedOpportunitiesCount() { return relatedOpportunitiesCount; }
    public void setRelatedOpportunitiesCount(int relatedOpportunitiesCount) { this.relatedOpportunitiesCount = relatedOpportunitiesCount; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public String getCreatedAt() { return createdAt; }
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    public String getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(String updatedAt) { this.updatedAt = updatedAt; }

    public List<LearningMilestone> getMilestones() { return milestones; }
    public void setMilestones(List<LearningMilestone> milestones) { this.milestones = milestones; }

    public int getCompletionPercent() {
        if (milestones == null || milestones.isEmpty()) return 0;
        long done = milestones.stream().filter(LearningMilestone::isCompleted).count();
        return (int) Math.round((done * 100.0) / milestones.size());
    }
}
