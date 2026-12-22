package com.rahul.jodaan.service;

import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.OpportunityRepository;
import com.rahul.jodaan.util.DateFormatter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Computes transparent opportunity match scores using:
 * Skill match (40%), Branch/Year eligibility (25%), Goal relevance (20%),
 * Deadline urgency (10%), and Language/Location preference (5%).
 */
public class OpportunityMatchingService {

    private final OpportunityRepository opportunityRepository = new OpportunityRepository();

    public List<MatchRecommendation> getRankedOpportunities(StudentProfile profile, boolean includeScamDemos) {
        return getRankedOpportunities(profile != null ? profile.getUserId() : 0, profile, includeScamDemos);
    }

    public List<MatchRecommendation> getRankedOpportunities(int userId, StudentProfile profile, boolean includeScamDemos) {
        List<Opportunity> all = opportunityRepository.findAllForUser(userId);
        List<MatchRecommendation> recommendations = new ArrayList<>();

        for (Opportunity opp : all) {
            if ("REMOVED".equalsIgnoreCase(opp.getStatus()) || "PENDING_REVIEW".equalsIgnoreCase(opp.getStatus())) continue;
            if (!includeScamDemos && opp.getTitle().contains("[SCAM DEMO]")) {
                continue;
            }
            // Include the same skills inferred from the listing that AvsarRank uses.
            EligibilityExtractor.enrichSkills(opp);
            recommendations.add(evaluateMatch(profile, opp));
        }

        recommendations.sort(Comparator.comparingInt(MatchRecommendation::getMatchScore).reversed()
                .thenComparingLong(r -> DateFormatter.daysUntil(r.getOpportunity().getDeadline())));
        return recommendations;
    }

    public List<Opportunity> getNearestDeadlines(int userId, int limit) {
        List<Opportunity> all = opportunityRepository.findAllForUser(userId);
        PriorityQueue<Opportunity> pq = new PriorityQueue<>(
                Comparator.comparingLong(o -> Math.max(0, DateFormatter.daysUntil(o.getDeadline()))));

        for (Opportunity opp : all) {
            if (opp.getTitle().contains("[SCAM DEMO]")) continue;
            long days = DateFormatter.daysUntil(opp.getDeadline());
            if (!opp.isClosed() && !"PENDING_REVIEW".equalsIgnoreCase(opp.getStatus()) && days != Long.MAX_VALUE) {
                pq.offer(opp);
            }
        }

        List<Opportunity> nearest = new ArrayList<>();
        while (!pq.isEmpty() && nearest.size() < limit) {
            nearest.add(pq.poll());
        }
        return nearest;
    }

    public MatchRecommendation evaluateMatch(StudentProfile profile, Opportunity opp) {
        MatchRecommendation rec = new MatchRecommendation();
        rec.setTargetId(opp.getId());
        rec.setTitle(opp.getTitle());
        rec.setSubtitle(opp.getOrganization() + " • " + opp.getType());
        rec.setCategory("OPPORTUNITY");
        rec.setOpportunity(opp);

        if (profile == null) {
            rec.setMatchScore(50);
            rec.getReasons().add("Default score (no student profile loaded)");
            return rec;
        }

        List<String> reasons = new ArrayList<>();
        List<String> missingSkills = new ArrayList<>();

        // 1. Skill match: 40%
        Set<String> studentSkills = new HashSet<>();
        for (String s : profile.getHaveSkills()) {
            studentSkills.add(s.toLowerCase(Locale.ROOT).trim());
        }

        List<String> required = opp.getRequiredSkills();
        int matchedCount = 0;
        for (String req : required) {
            if (studentSkills.contains(req.toLowerCase(Locale.ROOT).trim())) {
                matchedCount++;
            } else {
                missingSkills.add(req);
            }
        }

        double skillScore;
        if (required.isEmpty()) {
            skillScore = 36.0;
            reasons.add("Skill Match (36/40): No strict technical prerequisite");
        } else {
            double ratio = (double) matchedCount / required.size();
            skillScore = Math.min(37.0, Math.round(ratio * 37.0));
            reasons.add(String.format("Skill Match (%.0f/40): %d of %d required skills matched",
                    skillScore, matchedCount, required.size()));
        }

        // 2. Branch & Year eligibility: 25%
        boolean branchOk = isBranchEligible(profile.getBranch(), opp.getEligibleBranches());
        boolean yearOk = profile.getYear() >= opp.getMinYear() && profile.getYear() <= opp.getMaxYear();
        rec.setEligible(branchOk && yearOk);

        double eligibilityScore = 0.0;
        if (branchOk && yearOk) {
            eligibilityScore = 25.0;
            reasons.add("Eligibility (25/25): " + profile.getBranch() + " Year " + profile.getYear() + " is fully eligible");
        } else if (branchOk || yearOk) {
            eligibilityScore = 10.0;
            reasons.add("Eligibility (10/25): Partial match — check branch (" + opp.getEligibleBranches()
                    + ") or year (" + opp.getMinYear() + "-" + opp.getMaxYear() + ")");
        } else {
            reasons.add("Eligibility (0/25): Requires " + opp.getEligibleBranches()
                    + " (Year " + opp.getMinYear() + "-" + opp.getMaxYear() + ")");
        }

        // 3. Goal relevance: 20% (calibrated max 18 to keep top matches realistic)
        double goalScore = Math.min(18.0, computeGoalRelevance(profile.getGoal(), opp));
        reasons.add(String.format("Goal Fit (%.0f/20): Aligns with '%s'", goalScore, profile.getGoal()));

        // 4. Deadline urgency: 10%
        long daysLeft = DateFormatter.daysUntil(opp.getDeadline());
        double deadlineScore;
        if (opp.isClosed()) {
            deadlineScore = 0.0;
            reasons.add("Deadline (0/10): Application window closed");
        } else if (daysLeft == Long.MAX_VALUE) {
            deadlineScore = 0.0;
            reasons.add("Deadline (0/10): Check the closing date with the organizer.");
        } else if (daysLeft <= 7) {
            deadlineScore = 9.0;
            reasons.add("Deadline (9/10): Urgent — " + daysLeft + " days left, start preparing now");
        } else if (daysLeft <= 20) {
            deadlineScore = 7.0;
            reasons.add("Deadline (7/10): Upcoming in " + daysLeft + " days");
        } else {
            deadlineScore = 5.0;
            reasons.add("Deadline (5/10): Open for " + daysLeft + " days");
        }

        // 5. Language / location preference: 5%
        double prefScore;
        if (opp.isRemote()) {
            prefScore = 4.0;
            reasons.add("Preference (4/5): Remote / flexible access from " + profile.getDistrict());
        } else if (isLocal(profile, opp)) {
            prefScore = 4.0;
            reasons.add("Preference (4/5): Accessible Bihar location (" + opp.getLocation() + ")");
        } else {
            prefScore = 2.0;
            reasons.add("Preference (2/5): On-site at " + opp.getLocation());
        }

        int total = (int) Math.round(Math.min(96.0, skillScore + eligibilityScore + goalScore + deadlineScore + prefScore));
        rec.setMatchScore(total);
        rec.setReasons(reasons);
        rec.setMissingSkills(missingSkills);
        return rec;
    }

    boolean isLocal(StudentProfile profile, Opportunity opp) {
        if (profile == null || opp.getLocation() == null) return false;
        String location = opp.getLocation().toLowerCase(Locale.ROOT);
        String district = profile.getDistrict();
        return location.contains("bihar") || location.contains("patna") ||
                (district != null && !district.isBlank() && location.contains(district.trim().toLowerCase(Locale.ROOT)));
    }

    public boolean isBranchEligible(String studentBranch, String eligibleBranches) {
        return matchesBranch(studentBranch, eligibleBranches);
    }

    static boolean matchesBranch(String studentBranch, String eligibleBranches) {
        if (eligibleBranches == null || eligibleBranches.isBlank() || "ALL".equalsIgnoreCase(eligibleBranches.trim())
                || "All Branches".equalsIgnoreCase(eligibleBranches.trim())) {
            return true;
        }
        if (studentBranch == null || studentBranch.isBlank()) return false;
        String target = studentBranch.trim().toUpperCase(Locale.ROOT);
        for (String part : eligibleBranches.split(",")) {
            if (part.trim().equalsIgnoreCase(target)) {
                return true;
            }
        }
        return false;
    }

    private double computeGoalRelevance(String goal, Opportunity opp) {
        if (goal == null || goal.isBlank()) return 10.0;
        String g = goal.toLowerCase(Locale.ROOT);
        String hay = (opp.getTitle() + " " + opp.getType() + " " + opp.getDescription()).toLowerCase(Locale.ROOT);

        int hits = 0;
        String[] tokens = g.split("[\\s,/]+");
        for (String t : tokens) {
            if (t.length() >= 2 && hay.contains(t)) {
                hits++;
            }
        }
        if (hits >= 3) return 20.0;
        if (hits == 2) return 16.0;
        if (hits == 1) return 12.0;
        if ("Hackathon".equalsIgnoreCase(opp.getType()) || "Workshop".equalsIgnoreCase(opp.getType())) {
            return 10.0;
        }
        return 6.0;
    }

    public int calculateProfileCompleteness(StudentProfile profile) {
        if (profile == null) return 0;
        int score = 20; // account exists
        if (profile.getBranch() != null && !profile.getBranch().isBlank()) score += 15;
        if (profile.getGoal() != null && !profile.getGoal().isBlank()) score += 15;
        if (profile.getBio() != null && !profile.getBio().isBlank()) score += 15;
        if (!profile.getHaveSkills().isEmpty()) score += 20;
        if (!profile.getNeedSkills().isEmpty()) score += 10;
        if (!profile.getOfferSkills().isEmpty()) score += 5;
        return Math.min(100, score);
    }

    public int calculateSkillGapScore(StudentProfile profile, List<MatchRecommendation> topOpps) {
        if (profile == null || topOpps == null || topOpps.isEmpty()) return 0;
        Set<String> missingUnion = new HashSet<>();
        int count = Math.min(3, topOpps.size());
        for (int i = 0; i < count; i++) {
            missingUnion.addAll(topOpps.get(i).getMissingSkills());
        }
        return Math.min(100, missingUnion.size() * 15);
    }

    public void applyToOpportunity(int userId, int oppId) {
        opportunityRepository.saveOrUpdateApplication(userId, oppId, "APPLIED");
    }

    public void saveOpportunity(int userId, int oppId) {
        opportunityRepository.saveOrUpdateApplication(userId, oppId, "SAVED");
    }
}
