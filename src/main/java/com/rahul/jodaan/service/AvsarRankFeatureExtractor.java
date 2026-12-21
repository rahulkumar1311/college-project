package com.rahul.jodaan.service;

import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.ScamResult;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.util.DateFormatter;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Extracts the 20 numerical features for each (StudentProfile, Opportunity) pair
 * used by the AvsarRank Random Forest and Logistic Regression models.
 */
public class AvsarRankFeatureExtractor {

    public static final String[] FEATURE_NAMES = {
            "skill_match_ratio",
            "missing_skill_count",
            "branch_eligible",
            "year_eligible",
            "goal_match_score",
            "days_to_deadline",
            "deadline_urgency",
            "stipend_norm",
            "fee_amount",
            "is_remote",
            "location_match",
            "source_trust_score",
            "scam_risk_score",
            "applicants_norm",
            "opp_type_encoded",
            "profile_completeness",
            "skill_gap_score",
            "org_verified",
            "description_length",
            "required_skill_count"
    };

    private final OpportunityMatchingService matchingService;
    private final ScamShieldService scamShieldService;

    public AvsarRankFeatureExtractor(OpportunityMatchingService matchingService, ScamShieldService scamShieldService) {
        this.matchingService = matchingService;
        this.scamShieldService = scamShieldService;
    }

    public double[] extract(StudentProfile profile, Opportunity opp,
                            double sourceTrustScore, int applicantsCount, boolean orgVerified) {
        double[] f = new double[20];

        List<String> reqSkills = opp.getRequiredSkills();
        int reqCount = reqSkills.size();
        int matched = 0;
        if (profile != null && !reqSkills.isEmpty()) {
            Set<String> have = new HashSet<>();
            for (String s : profile.getHaveSkills()) have.add(s.toLowerCase(Locale.ROOT).trim());
            for (String r : reqSkills) {
                if (have.contains(r.toLowerCase(Locale.ROOT).trim())) matched++;
            }
        }
        double skillRatio = reqCount == 0 ? 1.0 : (double) matched / reqCount;
        int missingCount = Math.max(0, reqCount - matched);

        boolean branchOk = profile != null && matchingService.isBranchEligible(profile.getBranch(), opp.getEligibleBranches());
        boolean yearOk = profile != null && profile.getYear() >= opp.getMinYear() && profile.getYear() <= opp.getMaxYear();

        MatchRecommendation eval = matchingService.evaluateMatch(profile, opp);
        double goalNorm = Math.min(1.0, eval.getMatchScore() / 100.0);

        long daysLeft = DateFormatter.daysUntil(opp.getDeadline());
        double clampedDays = Math.max(-10, Math.min(60, daysLeft));
        double urgency = daysLeft < 0 ? 0.0 : (daysLeft <= 7 ? 0.95 : (daysLeft <= 15 ? 0.65 : 0.35));

        double stipendNorm = estimateStipendNorm(opp.getDescription());
        double fee = opp.getFeeAmount();
        double isRemote = opp.isRemote() ? 1.0 : 0.0;
        double locMatch = opp.isRemote() || matchingService.isLocal(profile, opp) ? 1.0 : 0.0;

        ScamResult scam = scamShieldService.analyze(
                opp.getTitle() + " " + opp.getDescription(),
                opp.getOrganization(),
                String.valueOf(opp.getFeeAmount()),
                opp.getContactEmail(),
                ""
        );

        double applicantsNorm = Math.min(1.0, applicantsCount / 1500.0);
        double typeEncoded = encodeType(opp.getType());
        double completeness = matchingService.calculateProfileCompleteness(profile) / 100.0;
        double skillGap = Math.min(1.0, missingCount * 0.20);
        double descLen = opp.getDescription() == null ? 0.0 : Math.min(300.0, opp.getDescription().length());

        f[0] = skillRatio;
        f[1] = missingCount;
        f[2] = branchOk ? 1.0 : 0.0;
        f[3] = yearOk ? 1.0 : 0.0;
        f[4] = goalNorm;
        f[5] = clampedDays;
        f[6] = urgency;
        f[7] = stipendNorm;
        f[8] = fee;
        f[9] = isRemote;
        f[10] = locMatch;
        f[11] = sourceTrustScore;
        f[12] = scam.getRiskScore();
        f[13] = applicantsNorm;
        f[14] = typeEncoded;
        f[15] = completeness;
        f[16] = skillGap;
        f[17] = orgVerified ? 1.0 : 0.0;
        f[18] = descLen;
        f[19] = reqCount;
        return f;
    }

    private double estimateStipendNorm(String desc) {
        if (desc == null) return 0.3;
        String lower = desc.toLowerCase(Locale.ROOT);
        if (lower.contains("1,50,000") || lower.contains("10 lakh") || lower.contains("50,000")) return 0.85;
        if (lower.contains("12,000") || lower.contains("15,000") || lower.contains("10,000")) return 0.60;
        if (lower.contains("8,000")) return 0.45;
        return 0.35;
    }

    private double encodeType(String type) {
        if (type == null) return 1.0;
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "internship" -> 1.0;
            case "hackathon" -> 2.0;
            case "scholarship", "govt scheme" -> 3.0;
            case "research", "competition", "workshop" -> 4.0;
            default -> 1.0;
        };
    }
}
