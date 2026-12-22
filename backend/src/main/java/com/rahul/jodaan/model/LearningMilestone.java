package com.rahul.jodaan.model;

/**
 * Individual milestone inside a student's persistent learning plan.
 */
public class LearningMilestone {
    private int id;
    private int planId;
    private String title;
    private String dueDate;
    private boolean completed;
    private int sortOrder;

    public LearningMilestone() {}

    public LearningMilestone(int id, int planId, String title, String dueDate, boolean completed, int sortOrder) {
        this.id = id;
        this.planId = planId;
        this.title = title;
        this.dueDate = dueDate;
        this.completed = completed;
        this.sortOrder = sortOrder;
    }

    public int getId() { return id; }
    public void setId(int id) { this.id = id; }

    public int getPlanId() { return planId; }
    public void setPlanId(int planId) { this.planId = planId; }

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }

    public String getDueDate() { return dueDate; }
    public void setDueDate(String dueDate) { this.dueDate = dueDate; }

    public boolean isCompleted() { return completed; }
    public void setCompleted(boolean completed) { this.completed = completed; }

    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
}
