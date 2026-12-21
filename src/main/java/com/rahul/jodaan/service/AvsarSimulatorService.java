package com.rahul.jodaan.service;

import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.OpportunityRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Simulates how learning new skills expands a student's matched opportunities.
 * Pure Java calculation over the student's current HAVE skills and active SQLite opportunities.
 */
public class AvsarSimulatorService {

    public record SkillGain(String skill, int additionalMatches) {}

    public record SkillCombination(
            String firstSkill,
            String secondSkill,
            int beforeMatches,
            int afterMatches,
            int additionalMatches
    ) {
        public String label() {
            if (secondSkill == null || secondSkill.isBlank()) return firstSkill;
            return firstSkill + " + " + secondSkill;
        }
    }

    public record SimulationResult(
            List<String> currentSkills,
            int currentMatches,
            int totalOpportunities,
            int targetDays,
            List<SkillGain> skillGains,
            SkillCombination bestCombination
    ) {}

    private final OpportunityRepository opportunityRepository = new OpportunityRepository();

    public SimulationResult simulateForStudent(StudentProfile profile, int targetDays) {
        int userId = profile != null ? profile.getUserId() : 0;
        List<Opportunity> opportunities = opportunityRepository.findAllForUser(userId);
        List<Opportunity> active = new ArrayList<>();
        for (Opportunity opp : opportunities) {
            if ("REMOVED".equalsIgnoreCase(opp.getStatus()) || "PENDING_REVIEW".equalsIgnoreCase(opp.getStatus())) continue;
            if (opp.getTitle() != null && opp.getTitle().contains("[SCAM DEMO]")) continue;
            EligibilityExtractor.enrichSkills(opp);
            active.add(opp);
        }
        Set<String> have = new HashSet<>();
        List<String> displaySkills = new ArrayList<>();
        if (profile != null && profile.getHaveSkills() != null) {
            for (String s : profile.getHaveSkills()) {
                if (s != null && !s.isBlank()) {
                    have.add(norm(s));
                    displaySkills.add(s.trim());
                }
            }
        }
        return simulate(displaySkills, have, active, targetDays);
    }

    public SimulationResult simulate(List<String> displayCurrentSkills,
                                     Set<String> currentNormalizedSkills,
                                     List<Opportunity> opportunities,
                                     int targetDays) {
        Set<String> currentSet = currentNormalizedSkills == null ? Set.of() : currentNormalizedSkills;
        List<Opportunity> list = opportunities == null ? List.of() : opportunities;

        // Track canonical display casing for candidate skills across all opportunities
        Map<String, String> canonical = new LinkedHashMap<>();
        int baselineMatches = 0;

        List<Set<String>> oppSkillSets = new ArrayList<>(list.size());
        for (Opportunity opp : list) {
            Set<String> req = new HashSet<>();
            if (opp.getRequiredSkills() != null) {
                for (String raw : opp.getRequiredSkills()) {
                    if (raw == null || raw.isBlank()) continue;
                    String key = norm(raw);
                    req.add(key);
                    canonical.putIfAbsent(key, raw.trim());
                }
            }
            oppSkillSets.add(req);
            if (isMatched(currentSet, req)) {
                baselineMatches++;
            }
        }

        // Single-skill gain simulation
        Map<String, Integer> gainMap = new HashMap<>();
        for (String candidate : canonical.keySet()) {
            if (currentSet.contains(candidate)) continue;
            int added = 0;
            for (Set<String> req : oppSkillSets) {
                if (!isMatched(currentSet, req) && req.contains(candidate)) {
                    added++;
                }
            }
            if (added > 0) {
                gainMap.put(candidate, added);
            }
        }

        List<SkillGain> rankedGains = gainMap.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed()
                        .thenComparing(Map.Entry::getKey))
                .map(e -> new SkillGain(canonical.get(e.getKey()), e.getValue()))
                .toList();

        // Evaluate best pair among top 8 candidate skills
        List<String> topKeys = gainMap.entrySet().stream()
                .sorted(Comparator.<Map.Entry<String, Integer>>comparingInt(Map.Entry::getValue).reversed())
                .limit(8)
                .map(Map.Entry::getKey)
                .toList();

        SkillCombination best = null;
        if (topKeys.size() == 1) {
            String k = topKeys.getFirst();
            int add = gainMap.get(k);
            best = new SkillCombination(canonical.get(k), "", baselineMatches, baselineMatches + add, add);
        } else {
            for (int i = 0; i < topKeys.size(); i++) {
                for (int j = i + 1; j < topKeys.size(); j++) {
                    String a = topKeys.get(i);
                    String b = topKeys.get(j);
                    int add = 0;
                    for (Set<String> req : oppSkillSets) {
                        if (!isMatched(currentSet, req) && (req.contains(a) || req.contains(b))) {
                            add++;
                        }
                    }
                    if (best == null || add > best.additionalMatches()) {
                        best = new SkillCombination(
                                canonical.get(a),
                                canonical.get(b),
                                baselineMatches,
                                baselineMatches + add,
                                add
                        );
                    }
                }
            }
        }

        return new SimulationResult(
                new ArrayList<>(displayCurrentSkills),
                baselineMatches,
                list.size(),
                targetDays <= 0 ? 30 : targetDays,
                rankedGains,
                best
        );
    }

    public String buildLearningPlan(SimulationResult result) {
        if (result == null || result.bestCombination() == null) {
            return "You already match every skill required by the currently active opportunities. Keep building projects and apply early!";
        }
        SkillCombination best = result.bestCombination();
        int days = result.targetDays();
        int phase = Math.max(5, days / 3);
        String s1 = best.firstSkill();
        String s2 = best.secondSkill() == null || best.secondSkill().isBlank() ? "" : best.secondSkill();

        StringBuilder sb = new StringBuilder();
        sb.append("Jodaan ").append(days).append("-Day Learning Plan\n");
        sb.append("Target Combination: ").append(best.label()).append("\n");
        sb.append("Expected Impact: ").append(best.beforeMatches()).append(" -> ").append(best.afterMatches())
          .append(" matched opportunities (+").append(best.additionalMatches()).append(")\n\n");

        sb.append("Days 1-").append(phase).append(": Core Foundations\n");
        sb.append("- Learn syntax, core concepts, and common interview patterns in ").append(s1).append(".\n");
        if (!s2.isEmpty()) {
            sb.append("- Complete an introductory guided build in ").append(s2).append(".\n");
        }
        sb.append("- Practice 20-30 minutes daily and commit progress to GitHub.\n\n");

        sb.append("Days ").append(phase + 1).append("-").append(phase * 2).append(": Mini Project\n");
        sb.append("- Build one practical project combining ").append(best.label()).append(" with your current skills");
        if (!result.currentSkills().isEmpty()) {
            sb.append(" (").append(String.join(", ", result.currentSkills().stream().limit(3).toList())).append(")");
        }
        sb.append(".\n- Book a mentor review inside Jodaan Mentor & Team.\n\n");

        sb.append("Days ").append(phase * 2 + 1).append("-").append(days).append(": Portfolio & Applications\n");
        sb.append("- Add your project proof and certificate to Jodaan Proof Portfolio.\n");
        sb.append("- Apply to the top newly unlocked opportunities before their deadlines.\n");
        return sb.toString();
    }

    /** An opportunity counts as a skill match when it has no required skills or shares >= 1 required skill. */
    private boolean isMatched(Set<String> studentSkills, Set<String> requiredSkills) {
        if (requiredSkills.isEmpty()) return true;
        for (String r : requiredSkills) {
            if (studentSkills.contains(r)) return true;
        }
        return false;
    }

    private String norm(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }
}
