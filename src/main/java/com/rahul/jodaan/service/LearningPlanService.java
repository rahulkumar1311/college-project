package com.rahul.jodaan.service;

import com.rahul.jodaan.model.LearningMilestone;
import com.rahul.jodaan.model.LearningPlan;
import com.rahul.jodaan.repository.LearningPlanRepository;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Manages persistent learning plans created from the Avsar Simulator.
 * Completing a plan never automatically mutates HAVE skills or creates verified achievements.
 */
public class LearningPlanService {

    private final LearningPlanRepository repository = new LearningPlanRepository();

    public int createPlan(int userId, String skillName, LocalDate targetDate,
                          int relatedOpportunitiesCount, String notes) {
        if (userId <= 0) throw new IllegalArgumentException("Please sign in to save a learning plan.");
        if (skillName == null || skillName.isBlank()) throw new IllegalArgumentException("Skill name is required.");

        LocalDate start = LocalDate.now();
        LocalDate end = targetDate == null || targetDate.isBefore(start) ? start.plusDays(30) : targetDate;
        long totalDays = Math.max(3, end.toEpochDay() - start.toEpochDay());
        long p1 = Math.max(1, totalDays / 3);
        long p2 = Math.max(p1 + 1, (totalDays * 2) / 3);

        LearningPlan plan = new LearningPlan();
        plan.setUserId(userId);
        plan.setSkillName(skillName.trim());
        plan.setStartDate(start.toString());
        plan.setTargetDate(end.toString());
        plan.setStatus("ACTIVE");
        plan.setRelatedOpportunitiesCount(Math.max(0, relatedOpportunitiesCount));
        plan.setNotes(notes == null ? "" : notes.trim());

        List<LearningMilestone> milestones = new ArrayList<>();
        milestones.add(new LearningMilestone(0, 0,
                "Core concepts & fundamentals of " + skillName.trim(),
                start.plusDays(p1).toString(), false, 1));
        milestones.add(new LearningMilestone(0, 0,
                "Build one mini project using " + skillName.trim(),
                start.plusDays(p2).toString(), false, 2));
        milestones.add(new LearningMilestone(0, 0,
                "Review progress with a mentor and apply to matched opportunities",
                end.toString(), false, 3));

        return repository.createPlanWithMilestones(plan, milestones);
    }

    public List<LearningPlan> getPlansForStudent(int userId) {
        if (userId <= 0) return List.of();
        return repository.findByUserId(userId);
    }

    public List<LearningPlan> getActivePlansForStudent(int userId) {
        return getPlansForStudent(userId).stream()
                .filter(p -> "ACTIVE".equalsIgnoreCase(p.getStatus()))
                .toList();
    }

    /**
     * Updates a milestone's completion state.
     * Returns true when every milestone in the plan is now complete (caller should prompt the student
     * whether they want to add the skill to their profile — never auto-updates HAVE skills).
     */
    public boolean toggleMilestone(int planId, int milestoneId, int userId, boolean completed) {
        repository.updateMilestoneCompleted(milestoneId, userId, completed);
        LearningPlan updated = repository.findByIdForUser(planId, userId);
        if (updated == null) return false;
        boolean allDone = !updated.getMilestones().isEmpty()
                && updated.getMilestones().stream().allMatch(LearningMilestone::isCompleted);
        if (allDone && !"COMPLETED".equalsIgnoreCase(updated.getStatus())) {
            repository.updatePlanStatus(planId, userId, "COMPLETED");
            return true;
        } else if (!allDone && "COMPLETED".equalsIgnoreCase(updated.getStatus())) {
            repository.updatePlanStatus(planId, userId, "ACTIVE");
        }
        return false;
    }

    public void editMilestoneTitle(int milestoneId, int userId, String newTitle) {
        if (newTitle == null || newTitle.isBlank()) {
            throw new IllegalArgumentException("Milestone title cannot be empty.");
        }
        repository.updateMilestoneTitle(milestoneId, userId, newTitle);
    }

    public void addMilestone(int planId, int userId, String title, LocalDate dueDate) {
        if (title == null || title.isBlank()) {
            throw new IllegalArgumentException("Milestone title cannot be empty.");
        }
        repository.addMilestone(planId, userId, title, dueDate == null ? "" : dueDate.toString());
    }

    public void pausePlan(int planId, int userId) {
        repository.updatePlanStatus(planId, userId, "PAUSED");
    }

    public void resumePlan(int planId, int userId) {
        repository.updatePlanStatus(planId, userId, "ACTIVE");
    }

    public boolean deletePlan(int planId, int userId) {
        return repository.deletePlan(planId, userId);
    }
}
