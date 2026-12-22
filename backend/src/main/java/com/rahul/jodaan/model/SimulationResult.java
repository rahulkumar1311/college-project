package com.rahul.jodaan.model;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete output of an Avsar Simulator run (single-skill, multi-skill, best-next, pair, and target-date analysis).
 */
public class SimulationResult {

    public static class SimulatedOpportunity {
        private final Opportunity opportunity;
        private final int currentScore;
        private final int projectedScore;
        private final List<String> originalMissingSkills;
        private final List<String> newlyCoveredSkills;
        private final List<String> remainingSkills;
        private final boolean eligible;
        private final boolean trusted;
        private final String eligibilityStatus;
        private final String trustStatus;
        private final boolean newlyMatched;
        private final boolean partialImprovement;
        private final boolean unknownDeadline;

        public SimulatedOpportunity(Opportunity opportunity, int currentScore, int projectedScore,
                                    List<String> originalMissingSkills, List<String> newlyCoveredSkills,
                                    List<String> remainingSkills, boolean eligible, boolean trusted,
                                    String eligibilityStatus, String trustStatus,
                                    boolean newlyMatched, boolean partialImprovement, boolean unknownDeadline) {
            this.opportunity = opportunity;
            this.currentScore = currentScore;
            this.projectedScore = projectedScore;
            this.originalMissingSkills = originalMissingSkills;
            this.newlyCoveredSkills = newlyCoveredSkills;
            this.remainingSkills = remainingSkills;
            this.eligible = eligible;
            this.trusted = trusted;
            this.eligibilityStatus = eligibilityStatus;
            this.trustStatus = trustStatus;
            this.newlyMatched = newlyMatched;
            this.partialImprovement = partialImprovement;
            this.unknownDeadline = unknownDeadline;
        }

        public Opportunity getOpportunity() { return opportunity; }
        public int getCurrentScore() { return currentScore; }
        public int getProjectedScore() { return projectedScore; }
        public List<String> getOriginalMissingSkills() { return originalMissingSkills; }
        public List<String> getNewlyCoveredSkills() { return newlyCoveredSkills; }
        public List<String> getRemainingSkills() { return remainingSkills; }
        public boolean isEligible() { return eligible; }
        public boolean isTrusted() { return trusted; }
        public String getEligibilityStatus() { return eligibilityStatus; }
        public String getTrustStatus() { return trustStatus; }
        public boolean isNewlyMatched() { return newlyMatched; }
        public boolean isPartialImprovement() { return partialImprovement; }
        public boolean isUnknownDeadline() { return unknownDeadline; }
    }

    private List<String> currentSkills = new ArrayList<>();
    private List<String> simulatedSkills = new ArrayList<>();
    private List<String> availableSkillsToAdd = new ArrayList<>();
    private LocalDate targetDate;
    private int currentMatches;
    private int projectedMatches;
    private int additionalMatches;
    private int partialImprovements;
    private int remainingSkillGapCount;
    private int excludedBeforeTargetCount;
    private int unknownDeadlineCount;
    private int totalConsideredOpportunities;
    private List<SkillRecommendation> topRecommendations = new ArrayList<>();
    private List<SkillCombination> topCombinations = new ArrayList<>();
    private List<SimulatedOpportunity> newlyMatchedOpportunities = new ArrayList<>();
    private List<SimulatedOpportunity> partialOpportunities = new ArrayList<>();
    private List<SimulatedOpportunity> unknownDeadlineOpportunities = new ArrayList<>();
    private Map<String, Integer> deadlineDistribution = new LinkedHashMap<>();
    private List<String> insights = new ArrayList<>();

    public List<String> getCurrentSkills() { return currentSkills; }
    public void setCurrentSkills(List<String> currentSkills) { this.currentSkills = currentSkills; }

    public List<String> getSimulatedSkills() { return simulatedSkills; }
    public void setSimulatedSkills(List<String> simulatedSkills) { this.simulatedSkills = simulatedSkills; }

    public List<String> getAvailableSkillsToAdd() { return availableSkillsToAdd; }
    public void setAvailableSkillsToAdd(List<String> availableSkillsToAdd) { this.availableSkillsToAdd = availableSkillsToAdd; }

    public LocalDate getTargetDate() { return targetDate; }
    public void setTargetDate(LocalDate targetDate) { this.targetDate = targetDate; }

    public int getCurrentMatches() { return currentMatches; }
    public void setCurrentMatches(int currentMatches) { this.currentMatches = currentMatches; }

    public int getProjectedMatches() { return projectedMatches; }
    public void setProjectedMatches(int projectedMatches) { this.projectedMatches = projectedMatches; }

    public int getAdditionalMatches() { return additionalMatches; }
    public void setAdditionalMatches(int additionalMatches) { this.additionalMatches = additionalMatches; }

    public int getPartialImprovements() { return partialImprovements; }
    public void setPartialImprovements(int partialImprovements) { this.partialImprovements = partialImprovements; }

    public int getRemainingSkillGapCount() { return remainingSkillGapCount; }
    public void setRemainingSkillGapCount(int remainingSkillGapCount) { this.remainingSkillGapCount = remainingSkillGapCount; }

    public int getExcludedBeforeTargetCount() { return excludedBeforeTargetCount; }
    public void setExcludedBeforeTargetCount(int excludedBeforeTargetCount) { this.excludedBeforeTargetCount = excludedBeforeTargetCount; }

    public int getUnknownDeadlineCount() { return unknownDeadlineCount; }
    public void setUnknownDeadlineCount(int unknownDeadlineCount) { this.unknownDeadlineCount = unknownDeadlineCount; }

    public int getTotalConsideredOpportunities() { return totalConsideredOpportunities; }
    public void setTotalConsideredOpportunities(int totalConsideredOpportunities) { this.totalConsideredOpportunities = totalConsideredOpportunities; }

    public List<SkillRecommendation> getTopRecommendations() { return topRecommendations; }
    public void setTopRecommendations(List<SkillRecommendation> topRecommendations) { this.topRecommendations = topRecommendations; }

    public List<SkillCombination> getTopCombinations() { return topCombinations; }
    public void setTopCombinations(List<SkillCombination> topCombinations) { this.topCombinations = topCombinations; }

    public List<SimulatedOpportunity> getNewlyMatchedOpportunities() { return newlyMatchedOpportunities; }
    public void setNewlyMatchedOpportunities(List<SimulatedOpportunity> newlyMatchedOpportunities) { this.newlyMatchedOpportunities = newlyMatchedOpportunities; }

    public List<SimulatedOpportunity> getPartialOpportunities() { return partialOpportunities; }
    public void setPartialOpportunities(List<SimulatedOpportunity> partialOpportunities) { this.partialOpportunities = partialOpportunities; }

    public List<SimulatedOpportunity> getUnknownDeadlineOpportunities() { return unknownDeadlineOpportunities; }
    public void setUnknownDeadlineOpportunities(List<SimulatedOpportunity> unknownDeadlineOpportunities) { this.unknownDeadlineOpportunities = unknownDeadlineOpportunities; }

    public Map<String, Integer> getDeadlineDistribution() { return deadlineDistribution; }
    public void setDeadlineDistribution(Map<String, Integer> deadlineDistribution) { this.deadlineDistribution = deadlineDistribution; }

    public List<String> getInsights() { return insights; }
    public void setInsights(List<String> insights) { this.insights = insights; }
}
