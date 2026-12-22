package com.rahul.jodaan.service;

import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Mentor;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.ResourceItem;
import com.rahul.jodaan.model.ScamResult;
import com.rahul.jodaan.model.SimulationResult;
import com.rahul.jodaan.model.SimulationResult.SimulatedOpportunity;
import com.rahul.jodaan.model.SkillCombination;
import com.rahul.jodaan.model.SkillRecommendation;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.MatchRepository;
import com.rahul.jodaan.repository.OpportunityRepository;
import com.rahul.jodaan.repository.ResourceRepository;
import com.rahul.jodaan.util.DateFormatter;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * Explainable Avsar Simulator engine.
 *
 * Core set formulas per eligible, trusted, deadline-feasible opportunity:
 *   MissingSkills   = RequiredSkills - CurrentSkills
 *   FutureSkills    = CurrentSkills UNION SimulatedSkills
 *   RemainingSkills = RequiredSkills - FutureSkills
 *
 * An opportunity is newly skill-matched iff:
 *   1. Original MissingSkills is non-empty
 *   2. RemainingSkills is empty
 *   3. Known mandatory eligibility rules (branch & year) are satisfied
 *   4. Existing trust/safety checks pass (not blocked / high scam risk)
 *   5. Deadline is feasible for the selected target date (or handled separately if unknown)
 *
 * Never mutates the student's real HAVE skills or claims guaranteed selection.
 */
public class AvsarSimulatorService {

    public static final int MAX_SIMULATED_SKILLS = 5;

    private final OpportunityRepository opportunityRepository = new OpportunityRepository();
    private final OpportunityMatchingService matchingService = new OpportunityMatchingService();
    private final ScamShieldService scamShieldService = new ScamShieldService();
    private final SkillRecommendationService recommendationService = new SkillRecommendationService();
    private final MatchRepository matchRepository = new MatchRepository();
    private final ResourceRepository resourceRepository = new ResourceRepository();

    /** Full database-backed simulation for an authenticated student. */
    public SimulationResult simulateForStudent(StudentProfile profile,
                                               List<String> simulatedSkills,
                                               LocalDate targetDate) {
        int userId = profile != null ? profile.getUserId() : 0;
        List<Opportunity> opportunities = opportunityRepository.findAllForUser(userId);
        List<Mentor> mentors = safeLoadMentors();
        List<ResourceItem> resources = safeLoadResources();
        return simulate(profile, opportunities, simulatedSkills, targetDate, mentors, resources, true);
    }

    /** Pure, deterministic simulation entry point for testing with isolated fixtures. */
    public SimulationResult simulate(StudentProfile profile,
                                     List<Opportunity> rawOpportunities,
                                     List<String> simulatedSkills,
                                     LocalDate targetDate,
                                     List<Mentor> mentors,
                                     List<ResourceItem> resources,
                                     boolean enrichInferredSkills) {
        LocalDate effectiveTarget = targetDate == null ? LocalDate.now().plusDays(30) : targetDate;
        SimulationResult result = new SimulationResult();
        result.setTargetDate(effectiveTarget);

        // 1. Copy current HAVE skills without mutating the StudentProfile
        Set<String> currentSet = new HashSet<>();
        Map<String, String> canonical = new LinkedHashMap<>();
        List<String> currentDisplay = new ArrayList<>();
        if (profile != null && profile.getHaveSkills() != null) {
            for (String s : profile.getHaveSkills()) {
                if (s == null || s.isBlank()) continue;
                String key = norm(s);
                if (currentSet.add(key)) {
                    canonical.put(key, s.trim());
                    currentDisplay.add(s.trim());
                }
            }
        }
        result.setCurrentSkills(currentDisplay);

        // 2. Sanitize simulated skills (max 5, deduplicated, excluding existing HAVE skills)
        Set<String> simulatedSet = new HashSet<>();
        List<String> simulatedDisplay = new ArrayList<>();
        if (simulatedSkills != null) {
            for (String s : simulatedSkills) {
                if (simulatedDisplay.size() >= MAX_SIMULATED_SKILLS) break;
                if (s == null || s.isBlank()) continue;
                String key = norm(s);
                if (!currentSet.contains(key) && simulatedSet.add(key)) {
                    canonical.putIfAbsent(key, s.trim());
                    simulatedDisplay.add(s.trim());
                }
            }
        }
        result.setSimulatedSkills(simulatedDisplay);

        Set<String> futureSet = new HashSet<>(currentSet);
        futureSet.addAll(simulatedSet);

        // Build projected profile copy strictly for scoring — original profile is NEVER modified
        StudentProfile projectedProfile = copyProfileWithSkills(profile, futureSet, canonical);

        // 3. Deduplicate opportunities by normalized (title + organization + deadline)
        List<Opportunity> deduped = deduplicateOpportunities(rawOpportunities, enrichInferredSkills);

        int currentMatches = 0;
        int projectedMatches = 0;
        int excludedBeforeTarget = 0;
        Set<String> remainingGapSkills = new HashSet<>();
        TreeSet<String> availableMissingSkills = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        List<SkillRecommendationService.PreparedOpportunity> missingEligibleTrusted = new ArrayList<>();
        List<SimulatedOpportunity> newlyMatchedList = new ArrayList<>();
        List<SimulatedOpportunity> partialList = new ArrayList<>();
        List<SimulatedOpportunity> unknownDeadlineList = new ArrayList<>();

        Map<String, Integer> deadlineBuckets = new LinkedHashMap<>();
        deadlineBuckets.put("Within 7 Days", 0);
        deadlineBuckets.put("8-15 Days", 0);
        deadlineBuckets.put("16-30 Days", 0);
        deadlineBuckets.put("31+ Days", 0);
        deadlineBuckets.put("Unknown", 0);

        for (Opportunity opp : deduped) {
            if ("REMOVED".equalsIgnoreCase(opp.getStatus()) || "PENDING_REVIEW".equalsIgnoreCase(opp.getStatus())) {
                continue;
            }

            // Collect normalized required skills
            Set<String> requiredSet = new HashSet<>();
            Map<String, String> oppCanonical = new HashMap<>();
            if (opp.getRequiredSkills() != null) {
                for (String raw : opp.getRequiredSkills()) {
                    if (raw == null || raw.isBlank()) continue;
                    String k = norm(raw);
                    requiredSet.add(k);
                    oppCanonical.putIfAbsent(k, raw.trim());
                    canonical.putIfAbsent(k, raw.trim());
                    if (!currentSet.contains(k)) {
                        availableMissingSkills.add(canonical.get(k));
                    }
                }
            }

            // Trust & safety check (existing Scam Shield + explicit blocked status)
            TrustCheck trust = evaluateTrust(opp);
            boolean trusted = trust.trusted;

            // Mandatory eligibility check (never treat unknown as confirmed eligible)
            EligibilityEval elig = evaluateMandatoryEligibility(profile, opp);
            boolean eligible = elig.eligible;

            // Deadline feasibility relative to chosen target date
            LocalDate deadlineDate = parseIsoDate(opp.getDeadline());
            boolean unknownDeadline = (deadlineDate == null);

            if (!unknownDeadline && deadlineDate.isBefore(effectiveTarget)) {
                excludedBeforeTarget++;
                continue;
            }

            // Track deadline distribution for considered opportunities
            if (unknownDeadline) {
                deadlineBuckets.compute("Unknown", (k, v) -> v + 1);
            } else {
                long daysFromNow = ChronoUnit.DAYS.between(LocalDate.now(), deadlineDate);
                if (daysFromNow <= 7) deadlineBuckets.compute("Within 7 Days", (k, v) -> v + 1);
                else if (daysFromNow <= 15) deadlineBuckets.compute("8-15 Days", (k, v) -> v + 1);
                else if (daysFromNow <= 30) deadlineBuckets.compute("16-30 Days", (k, v) -> v + 1);
                else deadlineBuckets.compute("31+ Days", (k, v) -> v + 1);
            }

            // Set math: MissingSkills, RemainingSkills, NewlyCoveredSkills
            Set<String> originalMissing = new HashSet<>(requiredSet);
            originalMissing.removeAll(currentSet);

            Set<String> remaining = new HashSet<>(requiredSet);
            remaining.removeAll(futureSet);

            Set<String> newlyCovered = new HashSet<>(originalMissing);
            newlyCovered.removeAll(remaining);

            boolean hasRequirements = !requiredSet.isEmpty();
            boolean isCurrentlyMatched = eligible && trusted && hasRequirements && originalMissing.isEmpty();
            boolean isProjectedMatched = eligible && trusted && hasRequirements && remaining.isEmpty();
            boolean isNewlyMatched = eligible && trusted && !originalMissing.isEmpty() && remaining.isEmpty();
            boolean isPartialImprovement = eligible && trusted && !originalMissing.isEmpty()
                    && !remaining.isEmpty() && !newlyCovered.isEmpty();

            // Reuse existing OpportunityMatchingService scoring formula without modifying it
            MatchRecommendation currentRec = matchingService.evaluateMatch(profile, opp);
            MatchRecommendation projectedRec = matchingService.evaluateMatch(projectedProfile, opp);

            SimulatedOpportunity simOpp = new SimulatedOpportunity(
                    opp,
                    currentRec.getMatchScore(),
                    projectedRec.getMatchScore(),
                    toDisplayList(originalMissing, oppCanonical, canonical),
                    toDisplayList(newlyCovered, oppCanonical, canonical),
                    toDisplayList(remaining, oppCanonical, canonical),
                    eligible,
                    trusted,
                    elig.status,
                    trust.status,
                    isNewlyMatched,
                    isPartialImprovement,
                    unknownDeadline
            );

            if (unknownDeadline) {
                unknownDeadlineList.add(simOpp);
            }

            if (eligible && trusted && hasRequirements && !originalMissing.isEmpty()) {
                missingEligibleTrusted.add(new SkillRecommendationService.PreparedOpportunity(opp, originalMissing));
            }

            if (isCurrentlyMatched) {
                currentMatches++;
            }
            if (isProjectedMatched) {
                projectedMatches++;
            }
            if (isNewlyMatched) {
                newlyMatchedList.add(simOpp);
            } else if (isPartialImprovement) {
                partialList.add(simOpp);
            }
            if (eligible && trusted) {
                remainingGapSkills.addAll(remaining);
            }
        }

        // Rank newly matched opportunities deterministically by projected score desc, deadline asc, title asc
        Comparator<SimulatedOpportunity> oppCmp = Comparator
                .comparingInt(SimulatedOpportunity::getProjectedScore).reversed()
                .thenComparingLong(so -> DateFormatter.daysUntil(so.getOpportunity().getDeadline()))
                .thenComparing(so -> so.getOpportunity().getTitle() == null ? "" : so.getOpportunity().getTitle());
        newlyMatchedList.sort(oppCmp);
        partialList.sort(oppCmp);

        // Best next skill & best two-skill combination using precomputed MissingExactlyOne / MissingExactlyTwo
        SkillRecommendationService.RankingOutput ranking = recommendationService.rankSkillsAndCombinations(
                missingEligibleTrusted, canonical, currentMatches, mentors, resources);

        result.setAvailableSkillsToAdd(new ArrayList<>(availableMissingSkills));
        result.setCurrentMatches(currentMatches);
        result.setProjectedMatches(projectedMatches);
        result.setAdditionalMatches(Math.max(0, projectedMatches - currentMatches));
        result.setPartialImprovements(partialList.size());
        result.setRemainingSkillGapCount(remainingGapSkills.size());
        result.setExcludedBeforeTargetCount(excludedBeforeTarget);
        result.setUnknownDeadlineCount(unknownDeadlineList.size());
        result.setTotalConsideredOpportunities(deduped.size() - excludedBeforeTarget);
        result.setTopRecommendations(ranking.topSkills());
        result.setTopCombinations(ranking.topPairs());
        result.setNewlyMatchedOpportunities(newlyMatchedList);
        result.setPartialOpportunities(partialList);
        result.setUnknownDeadlineOpportunities(unknownDeadlineList);
        result.setDeadlineDistribution(deadlineBuckets);
        result.setInsights(buildEnglishInsights(result));
        return result;
    }

    private List<String> buildEnglishInsights(SimulationResult r) {
        List<String> list = new ArrayList<>();
        if (!r.getSimulatedSkills().isEmpty()) {
            String simNames = String.join(" and ", r.getSimulatedSkills());
            list.add("Learning " + simNames + " could complete skill requirements for "
                    + r.getAdditionalMatches() + " additional "
                    + (r.getAdditionalMatches() == 1 ? "opportunity" : "opportunities") + ".");
            if (r.getPartialImprovements() > 0) {
                list.add("It also reduces skill gaps on " + r.getPartialImprovements()
                        + " additional " + (r.getPartialImprovements() == 1 ? "opportunity" : "opportunities")
                        + " (partial matches).");
            }
        } else if (!r.getTopRecommendations().isEmpty()) {
            SkillRecommendation top = r.getTopRecommendations().getFirst();
            list.add("Learning " + top.getSkill() + " could complete skill requirements for "
                    + top.getNewlyMatchedCount() + " more "
                    + (top.getNewlyMatchedCount() == 1 ? "opportunity" : "opportunities") + ".");
        }

        if (!r.getTopCombinations().isEmpty()) {
            SkillCombination bestPair = r.getTopCombinations().getFirst();
            if (bestPair.getCombinationOnlyGain() > 0) {
                list.add("Learning " + bestPair.getFirstSkill() + " and " + bestPair.getSecondSkill()
                        + " together unlocks " + bestPair.getTotalNewMatches() + " matches, including "
                        + bestPair.getCombinationOnlyGain() + " that neither skill covers alone.");
            }
        }

        if (r.getExcludedBeforeTargetCount() > 0) {
            list.add(r.getExcludedBeforeTargetCount()
                    + (r.getExcludedBeforeTargetCount() == 1 ? " opportunity has" : " opportunities have")
                    + " a deadline before your selected target date and "
                    + (r.getExcludedBeforeTargetCount() == 1 ? "is" : "are")
                    + " excluded from both sides of the comparison.");
        }

        if (r.getUnknownDeadlineCount() > 0) {
            list.add(r.getUnknownDeadlineCount()
                    + (r.getUnknownDeadlineCount() == 1 ? " opportunity has" : " opportunities have")
                    + " an unknown deadline — verify the closing date on the official source.");
        }

        list.add("Note: Skill simulation estimates skill-requirement coverage only and never guarantees selection or internship acceptance.");
        return list;
    }

    private List<Opportunity> deduplicateOpportunities(List<Opportunity> raw, boolean enrichInferred) {
        if (raw == null || raw.isEmpty()) return List.of();
        Map<String, Opportunity> unique = new LinkedHashMap<>();
        for (Opportunity o : raw) {
            if (o == null) continue;
            if (enrichInferred) EligibilityExtractor.enrichSkills(o);
            String title = o.getTitle() == null ? "" : o.getTitle().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            String org = o.getOrganization() == null ? "" : o.getOrganization().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
            String dl = o.getDeadline() == null ? "" : o.getDeadline().trim();
            String key = title + "|" + org + "|" + dl;
            unique.putIfAbsent(key, o);
        }
        return new ArrayList<>(unique.values());
    }

    private record TrustCheck(boolean trusted, String status) {}
    private record EligibilityEval(boolean eligible, String status) {}

    private TrustCheck evaluateTrust(Opportunity opp) {
        if (opp.getTitle() != null && opp.getTitle().toUpperCase(Locale.ROOT).contains("[SCAM DEMO]")) {
            return new TrustCheck(false, "BLOCKED (Scam Demo)");
        }
        if (opp.getFeeAmount() > 0) {
            return new TrustCheck(false, "FLAGGED (Upfront Fee)");
        }
        String text = ((opp.getTitle() == null ? "" : opp.getTitle()) + " "
                + (opp.getDescription() == null ? "" : opp.getDescription())).trim();
        if (!text.isEmpty()) {
            ScamResult scam = scamShieldService.analyze(
                    text,
                    opp.getOrganization(),
                    opp.getFeeAmount() > 0 ? String.valueOf((int) opp.getFeeAmount()) : "",
                    opp.getContactEmail(),
                    opp.getSalaryText()
            );
            if ("HIGH".equalsIgnoreCase(scam.getRiskLevel())) {
                return new TrustCheck(false, "FLAGGED (High Risk " + scam.getRiskScore() + "/100)");
            }
            if ("MEDIUM".equalsIgnoreCase(scam.getRiskLevel())) {
                return new TrustCheck(true, "VERIFY (" + scam.getRiskScore() + "/100)");
            }
        }
        return new TrustCheck(true, "TRUSTED");
    }

    private EligibilityEval evaluateMandatoryEligibility(StudentProfile profile, Opportunity opp) {
        if (profile == null) {
            return new EligibilityEval(false, "UNKNOWN (No Profile)");
        }
        String branches = opp.getEligibleBranches();
        boolean branchKnown = branches != null && !branches.isBlank();
        boolean branchOk = branchKnown && matchingService.isBranchEligible(profile.getBranch(), branches);

        int minY = opp.getMinYear();
        int maxY = opp.getMaxYear();
        boolean yearKnown = minY > 0 && maxY > 0;
        boolean yearOk = yearKnown && profile.getYear() >= minY && profile.getYear() <= maxY;

        if (!branchKnown || !yearKnown) {
            return new EligibilityEval(false, "UNKNOWN (Check Source)");
        }
        if (branchOk && yearOk) {
            return new EligibilityEval(true, "ELIGIBLE");
        }
        return new EligibilityEval(false, "NOT ELIGIBLE");
    }

    private StudentProfile copyProfileWithSkills(StudentProfile source, Set<String> futureNormalized,
                                                 Map<String, String> canonical) {
        if (source == null) return null;
        StudentProfile copy = new StudentProfile();
        copy.setUserId(source.getUserId());
        copy.setCollegeName(source.getCollegeName());
        copy.setBranch(source.getBranch());
        copy.setYear(source.getYear());
        copy.setGoal(source.getGoal());
        copy.setLanguage(source.getLanguage());
        copy.setDistrict(source.getDistrict());
        List<String> skills = new ArrayList<>();
        for (String k : futureNormalized) {
            skills.add(canonical.getOrDefault(k, k));
        }
        copy.setHaveSkills(skills);
        return copy;
    }

    private LocalDate parseIsoDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim().substring(0, Math.min(10, raw.trim().length())));
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> toDisplayList(Set<String> keys, Map<String, String> local, Map<String, String> global) {
        return keys.stream()
                .sorted(String::compareTo)
                .map(k -> local.getOrDefault(k, global.getOrDefault(k, k)))
                .toList();
    }

    private List<Mentor> safeLoadMentors() {
        try { return matchRepository.findAllMentors(); } catch (Exception e) { return List.of(); }
    }

    private List<ResourceItem> safeLoadResources() {
        try { return resourceRepository.findAllResources(); } catch (Exception e) { return List.of(); }
    }

    private String norm(String s) {
        return s.trim().toLowerCase(Locale.ROOT);
    }
}
