package com.rahul.jodaan.service;

import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.ResourceItem;
import com.rahul.jodaan.model.SkillCombination;
import com.rahul.jodaan.model.SkillRecommendation;
import com.rahul.jodaan.util.DateFormatter;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Recommends the best next single skill and two-skill combinations using precomputed
 * missing-exactly-one and missing-exactly-two opportunity buckets.
 *
 * Complexity:
 * - Let N = eligible trusted opportunities, K = unique missing skills, P = candidate pairs (top C skills).
 * - Precomputation: O(N * averageRequiredSkills).
 * - Single-skill ranking: O(K log K).
 * - Pair ranking: O(C^2 log C) where C <= 12 (effectively constant for interactive UI).
 * - Space: O(N + K).
 */
public class SkillRecommendationService {

    public static class PreparedOpportunity {
        public final Opportunity opportunity;
        public final Set<String> missingNormalized;
        public final String earliestDateIso;

        public PreparedOpportunity(Opportunity opportunity, Set<String> missingNormalized) {
            this.opportunity = opportunity;
            this.missingNormalized = missingNormalized;
            this.earliestDateIso = opportunity.getDeadline();
        }
    }

    public record RankingOutput(List<SkillRecommendation> topSkills, List<SkillCombination> topPairs) {}

    public RankingOutput rankSkillsAndCombinations(List<PreparedOpportunity> missingOpportunities,
                                                   Map<String, String> canonicalSkillNames,
                                                   int baselineMatches,
                                                   List<Mentor> mentors,
                                                   List<ResourceItem> resources) {
        Map<String, Integer> singleGain = new HashMap<>();
        Map<String, Integer> partialGain = new HashMap<>();
        Map<String, PriorityQueue<String>> earliestDeadlines = new HashMap<>();
        Map<String, Integer> pairBothOnly = new HashMap<>();

        Comparator<String> isoDateCmp = Comparator.comparingLong(DateFormatter::daysUntil);

        for (PreparedOpportunity po : missingOpportunities) {
            Set<String> missing = po.missingNormalized;
            if (missing.isEmpty()) continue;

            // Count partial gains & earliest relevant deadline for every missing skill
            for (String skillKey : missing) {
                partialGain.merge(skillKey, 1, Integer::sum);
                if (po.earliestDateIso != null && !po.earliestDateIso.isBlank()
                        && DateFormatter.daysUntil(po.earliestDateIso) != Long.MAX_VALUE) {
                    earliestDeadlines.computeIfAbsent(skillKey, k -> new PriorityQueue<>(isoDateCmp))
                            .offer(po.earliestDateIso);
                }
            }

            if (missing.size() == 1) {
                String only = missing.iterator().next();
                singleGain.merge(only, 1, Integer::sum);
            } else if (missing.size() == 2) {
                List<String> pair = new ArrayList<>(missing);
                pair.sort(String::compareTo);
                String pairKey = pair.get(0) + "\u0000" + pair.get(1);
                pairBothOnly.merge(pairKey, 1, Integer::sum);
            }
        }

        // Collect all unique candidate skill keys deterministically
        Set<String> allCandidates = new HashSet<>(partialGain.keySet());
        List<SkillRecommendation> recommendations = new ArrayList<>();
        for (String key : allCandidates) {
            String display = canonicalSkillNames.getOrDefault(key, capitalize(key));
            int newly = singleGain.getOrDefault(key, 0);
            int totalWithSkill = partialGain.getOrDefault(key, 0);
            int partialOnly = Math.max(0, totalWithSkill - newly);
            PriorityQueue<String> pq = earliestDeadlines.get(key);
            String earliest = (pq == null || pq.isEmpty()) ? "No deadline" : DateFormatter.formatDisplay(pq.peek());

            int mentorCnt = countMentorsForSkill(mentors, key);
            int resourceCnt = countResourcesForSkill(resources, key);

            String explanation = buildSingleExplanation(display, newly, partialOnly, mentorCnt, resourceCnt);
            recommendations.add(new SkillRecommendation(display, newly, partialOnly, earliest, mentorCnt, resourceCnt, explanation));
        }

        // Deterministic sort: newly matched desc, partial desc, skill name asc
        recommendations.sort(Comparator.comparingInt(SkillRecommendation::getNewlyMatchedCount).reversed()
                .thenComparing(Comparator.comparingInt(SkillRecommendation::getPartialMatchCount).reversed())
                .thenComparing(r -> r.getSkill().toLowerCase(Locale.ROOT)));

        List<SkillRecommendation> topFive = recommendations.stream().limit(5).toList();

        // Build candidate list for pair evaluation (top 12 missing skills + any skill appearing in MissingExactlyTwo)
        Set<String> pairCandidateSet = new HashSet<>();
        for (SkillRecommendation r : recommendations.stream().limit(12).toList()) {
            pairCandidateSet.add(r.getSkill().toLowerCase(Locale.ROOT).trim());
        }
        for (String pairKey : pairBothOnly.keySet()) {
            String[] parts = pairKey.split("\u0000");
            if (parts.length == 2) {
                pairCandidateSet.add(parts[0]);
                pairCandidateSet.add(parts[1]);
            }
        }
        List<String> pairCandidates = new ArrayList<>(pairCandidateSet);
        pairCandidates.sort(String::compareTo);

        // PairGain(A, B) = SingleGain(A) + SingleGain(B) + OpportunitiesMissingExactlyBoth(A, B)
        Map<String, SkillCombination> pairMap = new LinkedHashMap<>();
        for (int i = 0; i < pairCandidates.size(); i++) {
            for (int j = i + 1; j < pairCandidates.size(); j++) {
                String a = pairCandidates.get(i);
                String b = pairCandidates.get(j);
                String key = a + "\u0000" + b;
                int gA = singleGain.getOrDefault(a, 0);
                int gB = singleGain.getOrDefault(b, 0);
                int both = pairBothOnly.getOrDefault(key, 0);
                int total = gA + gB + both;
                if (total <= 0) continue;

                String nameA = canonicalSkillNames.getOrDefault(a, capitalize(a));
                String nameB = canonicalSkillNames.getOrDefault(b, capitalize(b));
                String explanation = buildPairExplanation(nameA, nameB, gA, gB, both, total);
                pairMap.put(key, new SkillCombination(nameA, nameB, gA, gB, both, baselineMatches, explanation));
            }
        }

        List<SkillCombination> topPairs = pairMap.values().stream()
                .sorted(Comparator.comparingInt(SkillCombination::getTotalNewMatches).reversed()
                        .thenComparing(Comparator.comparingInt(SkillCombination::getCombinationOnlyGain).reversed())
                        .thenComparing(c -> c.getLabel().toLowerCase(Locale.ROOT)))
                .limit(5)
                .toList();

        return new RankingOutput(topFive, topPairs);
    }

    public int countMentorsForSkill(List<Mentor> mentors, String skillKey) {
        if (mentors == null || mentors.isEmpty()) return 0;
        String needle = skillKey.toLowerCase(Locale.ROOT).trim();
        int count = 0;
        for (Mentor m : mentors) {
            boolean match = false;
            if (m.getExpertise() != null && m.getExpertise().toLowerCase(Locale.ROOT).contains(needle)) match = true;
            if (!match && m.getTopics() != null && m.getTopics().toLowerCase(Locale.ROOT).contains(needle)) match = true;
            if (!match && m.getSkills() != null) {
                for (String s : m.getSkills()) {
                    if (s != null && s.toLowerCase(Locale.ROOT).contains(needle)) { match = true; break; }
                }
            }
            if (match) count++;
        }
        return count;
    }

    public int countResourcesForSkill(List<ResourceItem> resources, String skillKey) {
        if (resources == null || resources.isEmpty()) return 0;
        String needle = skillKey.toLowerCase(Locale.ROOT).trim();
        int count = 0;
        for (ResourceItem r : resources) {
            String hay = ((r.getTitle() == null ? "" : r.getTitle()) + " "
                    + (r.getCategory() == null ? "" : r.getCategory()) + " "
                    + (r.getDescription() == null ? "" : r.getDescription())).toLowerCase(Locale.ROOT);
            if (hay.contains(needle)) count++;
        }
        return count;
    }

    private String buildSingleExplanation(String skill, int newly, int partial, int mentors, int resources) {
        StringBuilder sb = new StringBuilder();
        if (newly > 0) {
            sb.append("Completes skill requirements for ").append(newly)
              .append(newly == 1 ? " opportunity" : " opportunities");
        } else {
            sb.append("Reduces skill gaps on ").append(partial)
              .append(partial == 1 ? " opportunity" : " opportunities");
        }
        if (newly > 0 && partial > 0) {
            sb.append(" and partially covers ").append(partial).append(" more");
        }
        sb.append(". Mentors: ").append(mentors).append(" · Resources: ").append(resources).append(".");
        return sb.toString();
    }

    private String buildPairExplanation(String a, String b, int gA, int gB, int both, int total) {
        StringBuilder sb = new StringBuilder();
        sb.append("Learning ").append(a).append(" (+").append(gA).append(") and ")
          .append(b).append(" (+").append(gB).append(") together covers ").append(total)
          .append(total == 1 ? " opportunity" : " opportunities");
        if (both > 0) {
            sb.append(", including ").append(both)
              .append(both == 1 ? " opportunity" : " opportunities")
              .append(" that neither skill unlocks alone.");
        } else {
            sb.append(" combined.");
        }
        return sb.toString();
    }

    private String capitalize(String s) {
        if (s == null || s.isBlank()) return "";
        return s.substring(0, 1).toUpperCase(Locale.ROOT) + s.substring(1);
    }
}
