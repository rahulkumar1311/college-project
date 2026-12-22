package com.rahul.jodaan.service;

import com.rahul.jodaan.model.EligibilityEvidence;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.OpportunityEligibility;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.util.DateFormatter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java NLP/rule-based Eligibility Extraction Engine.
 * Extracts branches, years, graduation years, degree, CGPA, skills, experience,
 * location/remote rules, team size, and documents with confidence & evidence snippets.
 * Never invents missing criteria: marks unstated fields as UNKNOWN.
 */
public class EligibilityExtractor {

    private static final List<String> SKILL_DICT = List.of(
            "Java", "Python", "Spring Boot", "React", "Node.js", "JavaScript", "TypeScript",
            "SQL", "PostgreSQL", "MySQL", "MongoDB", "DSA", "GenAI", "Machine Learning",
            "Deep Learning", "NLP", "Docker", "Kubernetes", "AWS", "GCP", "Azure",
            "C++", "Go", "Rust", "Kotlin", "Android", "Flutter", "UI/UX", "Figma",
            "Git", "REST API", "GraphQL", "Microservices", "Linux", "TensorFlow", "PyTorch"
    );

    private static final Pattern BRANCH_CODE = Pattern.compile("\\b((?i:cse|ece|eee|ee|ce)|IT|ME)\\b");
    private static final Pattern CGPA_PATTERN = Pattern.compile("(?:cgpa|gpa)\\s*(?:of|>=|:|at\\s+least|minimum)?\\s*(10(?:\\.0{1,2})?|\\d(?:\\.\\d{1,2})?)(?!\\d)", Pattern.CASE_INSENSITIVE);
    private static final Pattern PERCENT_PATTERN = Pattern.compile("(\\d{2})\\s*%\\s*(?:or\\s+above|minimum|marks|aggregate)", Pattern.CASE_INSENSITIVE);
    private static final Pattern GRAD_YEAR_PATTERN = Pattern.compile("\\b(202[5-9]|2030)\\b");
    private static final Pattern EXP_PATTERN = Pattern.compile("(\\d+)\\s*(?:-|to)?\\s*(\\d+)?\\+?\\s*years?\\s+(?:of\\s+)?experience", Pattern.CASE_INSENSITIVE);
    private static final Pattern TEAM_PATTERN = Pattern.compile("team(?:\\s+size)?\\s*(?:of|:)?\\s*(\\d+(?:\\s*(?:-|to)\\s*\\d+)?)\\s*(?:members|students|participants)?", Pattern.CASE_INSENSITIVE);

    public OpportunityEligibility extract(Opportunity opp) {
        OpportunityEligibility el = new OpportunityEligibility();
        if (opp == null) return el;
        el.setOpportunityId(opp.getId());

        String rawText = ((opp.getTitle() != null ? opp.getTitle() : "") + ". "
                + (opp.getDescription() != null ? opp.getDescription() : "")).trim();
        String lower = rawText.toLowerCase(Locale.ROOT);

        List<EligibilityEvidence> evidence = new ArrayList<>();
        double confSum = 0.0;
        int confCount = 0;

        // 1. Branches
        Set<String> branches = new LinkedHashSet<>();
        if (lower.contains("all branches") || lower.contains("any branch") || lower.contains("open to all")) {
            branches.add("All Branches");
        } else {
            Matcher code = BRANCH_CODE.matcher(rawText);
            while (code.find()) branches.add(code.group().toUpperCase(Locale.ROOT));
            if (lower.contains("computer science")) branches.add("CSE");
            if (lower.contains("information technology")) branches.add("IT");
            if (lower.contains("electronics")) branches.add("ECE");
            if (lower.contains("electrical")) branches.add("EE");
            if (lower.contains("mechanical")) branches.add("ME");
            if (lower.contains("civil")) branches.add("CE");
            if (lower.contains("ai/ml") || lower.contains("artificial intelligence")) branches.add("AI/ML");
            if (lower.contains("data science")) branches.add("Data Science");
        }
        if (opp.getEligibleBranches() != null && !opp.getEligibleBranches().isBlank()
                && !"ALL".equalsIgnoreCase(opp.getEligibleBranches()) && !"UNKNOWN".equalsIgnoreCase(opp.getEligibleBranches())) {
            el.setEligibleBranches(opp.getEligibleBranches());
            evidence.add(new EligibilityEvidence("Branches", opp.getEligibleBranches(), 0.95, "Structured field", "API"));
            confSum += 0.95; confCount++;
        } else if (!branches.isEmpty()) {
            String val = String.join(",", branches);
            el.setEligibleBranches(val);
            evidence.add(new EligibilityEvidence("Branches", val, 0.85, snippetNear(rawText, branches.iterator().next()), "RULE"));
            confSum += 0.85; confCount++;
        }

        // 2. Years (1st, 2nd, 3rd, 4th, final year, fresher)
        Set<String> years = new LinkedHashSet<>();
        if (lower.contains("1st year") || lower.contains("first year")) years.add("1st");
        if (lower.contains("2nd year") || lower.contains("second year")) years.add("2nd");
        if (lower.contains("3rd year") || lower.contains("third year") || lower.contains("pre-final")) years.add("3rd");
        if (lower.contains("4th year") || lower.replace("pre-final year", "").contains("final year")) years.add("4th");
        if (lower.contains("fresher") || lower.contains("entry level") || lower.contains("entry-level") || lower.contains("new grad")) years.add("Fresher");
        if (!years.isEmpty()) {
            String val = String.join(",", years);
            el.setEligibleYears(val);
            evidence.add(new EligibilityEvidence("Years", val, 0.82, snippetNear(rawText, years.iterator().next()), "RULE"));
            confSum += 0.82; confCount++;
        }

        // 3. Graduation years
        Matcher gradM = GRAD_YEAR_PATTERN.matcher(rawText);
        Set<String> gradYears = new LinkedHashSet<>();
        while (gradM.find()) gradYears.add(gradM.group(1));
        if (!gradYears.isEmpty()) {
            String val = String.join(",", gradYears);
            el.setGraduationYears(val);
            evidence.add(new EligibilityEvidence("Graduation Year", val, 0.85, snippetNear(rawText, gradYears.iterator().next()), "RULE"));
            confSum += 0.85; confCount++;
        }

        // 4. Degree
        Set<String> degrees = new LinkedHashSet<>();
        if (lower.contains("b.tech") || lower.contains("btech")) degrees.add("B.Tech");
        if (lower.contains("b.e.") || lower.contains("b.e ")) degrees.add("B.E.");
        if (lower.contains("m.tech") || lower.contains("mtech")) degrees.add("M.Tech");
        if (lower.contains("mca")) degrees.add("MCA");
        if (lower.contains("bca")) degrees.add("BCA");
        if (lower.contains("b.sc") || lower.contains("bsc")) degrees.add("B.Sc");
        if (lower.contains("diploma")) degrees.add("Diploma");
        if (lower.contains("any graduate")) degrees.add("Any Graduate");
        if (!degrees.isEmpty()) {
            String val = String.join(",", degrees);
            el.setDegree(val);
            evidence.add(new EligibilityEvidence("Degree", val, 0.88, snippetNear(rawText, degrees.iterator().next()), "RULE"));
            confSum += 0.88; confCount++;
        }

        // 5. CGPA / Percentage
        Matcher cgpaM = CGPA_PATTERN.matcher(rawText);
        if (cgpaM.find()) {
            double cgpa = Double.parseDouble(cgpaM.group(1));
            el.setMinCgpa(cgpa);
            evidence.add(new EligibilityEvidence("Minimum CGPA", String.valueOf(cgpa), 0.90, snippetNear(rawText, cgpaM.group(0)), "RULE"));
            confSum += 0.90; confCount++;
        } else {
            Matcher pctM = PERCENT_PATTERN.matcher(rawText);
            if (pctM.find()) {
                double pct = Double.parseDouble(pctM.group(1));
                double eq = Math.round((pct / 10.0) * 10.0) / 10.0;
                el.setMinCgpa(eq);
                evidence.add(new EligibilityEvidence("Minimum CGPA", eq + " (" + pctM.group(1) + "%)", 0.78, snippetNear(rawText, pctM.group(0)), "RULE"));
                confSum += 0.78; confCount++;
            }
        }

        // 6. Required Skills
        enrichSkills(opp);
        if (!opp.getRequiredSkills().isEmpty()) {
            String val = String.join(",", opp.getRequiredSkills());
            el.setRequiredSkills(val);
            evidence.add(new EligibilityEvidence("Skills", val, 0.88, "Matched from title/description", "RULE"));
            confSum += 0.88; confCount++;
        }

        // 7. Experience
        Matcher expM = EXP_PATTERN.matcher(rawText);
        if (expM.find()) {
            String expStr = expM.group(0);
            el.setExperienceText(expStr);
            try {
                int minE = Integer.parseInt(expM.group(1));
                opp.setExpMinYears(minE);
            } catch (Exception ignored) {}
            evidence.add(new EligibilityEvidence("Experience", expStr, 0.85, snippetNear(rawText, expStr), "RULE"));
            confSum += 0.85; confCount++;
        } else if (lower.contains("fresher") || lower.contains("internship") || lower.contains("0-1 year") || lower.contains("no prior experience")) {
            el.setExperienceText("0-1 years / Fresher");
            evidence.add(new EligibilityEvidence("Experience", "0-1 years / Fresher", 0.80, snippetNear(rawText, "fresher"), "RULE"));
            confSum += 0.80; confCount++;
        }

        // 8. Remote / Location
        if (opp.isRemote() || "REMOTE".equalsIgnoreCase(opp.getMode()) || lower.contains("remote") || lower.contains("work from home")) {
            el.setRemoteEligibility("Remote Eligible");
            el.setLocationRequirement(opp.getLocation() != null && !opp.getLocation().isBlank() ? opp.getLocation() : "Remote");
            evidence.add(new EligibilityEvidence("Mode/Location", el.getLocationRequirement(), 0.90, "Source / description", "RULE"));
            confSum += 0.90; confCount++;
        } else if (opp.getLocation() != null && !opp.getLocation().isBlank()) {
            el.setLocationRequirement(opp.getLocation());
        }

        // 9. Team size (Hackathons)
        Matcher tm = TEAM_PATTERN.matcher(rawText);
        if (tm.find()) {
            el.setTeamSize(tm.group(1) + " members");
            evidence.add(new EligibilityEvidence("Team Size", el.getTeamSize(), 0.82, snippetNear(rawText, tm.group(0)), "RULE"));
        }

        // 10. Documents
        List<String> docs = new ArrayList<>();
        if (lower.contains("resume") || lower.contains("cv")) docs.add("Resume/CV");
        if (lower.contains("transcript") || lower.contains("marksheet")) docs.add("Marksheet");
        if (lower.contains("college id") || lower.contains("student id")) docs.add("College ID");
        if (lower.contains("github") || lower.contains("portfolio")) docs.add("GitHub/Portfolio");
        if (!docs.isEmpty()) {
            el.setDocumentsRequired(String.join(", ", docs));
        }

        el.setFeeRequired(opp.getFeeAmount() > 0 ? ("₹" + (int) opp.getFeeAmount()) : "0 (Free)");
        el.setConfidenceScore(confCount == 0 ? 0.35 : Math.round((confSum / confCount) * 100.0) / 100.0);
        el.setEvidenceList(evidence);
        return el;
    }

    public EligibilityCheckResult evaluateStudentEligibility(StudentProfile profile, OpportunityEligibility el, Opportunity opp) {
        List<String> reasons = new ArrayList<>();
        if (profile == null) {
            reasons.add("Sign in with a Verified Student profile to check personalized eligibility.");
            return new EligibilityCheckResult("UNKNOWN", reasons);
        }

        boolean hardFail = false;
        boolean partial = false;
        boolean anyCriteriaChecked = false;

        // Branch check
        if (el != null && el.getEligibleBranches() != null && !el.getEligibleBranches().isBlank()
                && !"UNKNOWN".equalsIgnoreCase(el.getEligibleBranches()) && !"All Branches".equalsIgnoreCase(el.getEligibleBranches())) {
            anyCriteriaChecked = true;
            String br = profile.getBranch() == null ? "" : profile.getBranch().trim().toUpperCase(Locale.ROOT);
            if (br.isBlank()) {
                partial = true;
                reasons.add("Add your branch to check eligibility.");
            } else if (!OpportunityMatchingService.matchesBranch(br, el.getEligibleBranches())) {
                hardFail = true;
                reasons.add("Branch mismatch: your branch is " + br + ", listing requires " + el.getEligibleBranches() + ".");
            } else {
                reasons.add("Branch match: " + br + " is eligible.");
            }
        }

        // Year / Experience check
        if (opp != null && opp.getMinYear() > 0 && opp.getMaxYear() >= opp.getMinYear()
                && (opp.getMinYear() > 1 || opp.getMaxYear() < 4)) {
            anyCriteriaChecked = true;
            if (profile.getYear() < opp.getMinYear() || profile.getYear() > opp.getMaxYear()) {
                hardFail = true;
                reasons.add("The listing requires year " + opp.getMinYear() + " to " + opp.getMaxYear()
                        + ". Your profile shows year " + profile.getYear() + ".");
            }
        }
        if (opp != null && opp.getExpMinYears() >= 3) {
            anyCriteriaChecked = true;
            hardFail = true;
            reasons.add("Requires " + opp.getExpMinYears() + "+ years experience (not fresher-level).");
        } else if (el != null && el.getEligibleYears() != null && !el.getEligibleYears().isBlank()
                && !"UNKNOWN".equalsIgnoreCase(el.getEligibleYears())) {
            anyCriteriaChecked = true;
            String yrTag = profile.getYear() + (profile.getYear() == 1 ? "st" : profile.getYear() == 2 ? "nd" : profile.getYear() == 3 ? "rd" : "th");
            if (el.getEligibleYears().contains(yrTag) || el.getEligibleYears().contains("Fresher")) {
                reasons.add("You are Year " + profile.getYear() + " " + profile.getBranch() + ", matching " + el.getEligibleYears() + ".");
            } else {
                partial = true;
                reasons.add("Listing targets " + el.getEligibleYears() + " (you are Year " + profile.getYear() + ").");
            }
        }

        // CGPA check
        if (el != null && el.getMinCgpa() != null) {
            anyCriteriaChecked = true;
            if (profile.getCgpa() == null) {
                partial = true;
                reasons.add("Add your CGPA to check the minimum of " + el.getMinCgpa() + ".");
            } else if (profile.getCgpa() < el.getMinCgpa()) {
                hardFail = true;
                reasons.add("Your CGPA is below the listed minimum of " + el.getMinCgpa() + ".");
            } else {
                reasons.add("Your CGPA meets the listed minimum.");
            }
        }

        // Skills check
        if (opp != null && opp.getRequiredSkills() != null && !opp.getRequiredSkills().isEmpty()) {
            anyCriteriaChecked = true;
            List<String> matched = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            Set<String> haveLower = new LinkedHashSet<>();
            for (String s : profile.getHaveSkills()) haveLower.add(s.toLowerCase(Locale.ROOT));
            for (String req : opp.getRequiredSkills()) {
                if (haveLower.contains(req.toLowerCase(Locale.ROOT))) matched.add(req);
                else missing.add(req);
            }
            if (!matched.isEmpty()) reasons.add("Skills matched: " + String.join(", ", matched) + ".");
            if (!missing.isEmpty()) {
                partial = true;
                reasons.add("Skills to prepare: " + String.join(", ", missing.subList(0, Math.min(3, missing.size()))) + ".");
            }
        }

        // Deadline & Fee
        if (opp != null && opp.getDeadline() != null && !opp.getDeadline().isBlank()) {
            long days = DateFormatter.daysUntil(opp.getDeadline());
            if (days >= 0 && days <= 5) {
                reasons.add(days == 0 ? "Applications close today." : "Applications close in " + days + (days == 1 ? " day." : " days."));
            }
        }
        if (opp != null && opp.getFeeAmount() > 0) {
            reasons.add("Fee mentioned (₹" + (int) opp.getFeeAmount() + ") — verify carefully with Scam Shield.");
        }

        if (!anyCriteriaChecked) {
            reasons.add("Eligibility not clearly mentioned — check on official source.");
            return new EligibilityCheckResult("UNKNOWN", reasons);
        }
        if (hardFail) return new EligibilityCheckResult("NOT_ELIGIBLE", reasons);
        if (partial) return new EligibilityCheckResult("PARTIALLY_ELIGIBLE", reasons);
        return new EligibilityCheckResult("ELIGIBLE", reasons);
    }

    static void enrichSkills(Opportunity opp) {
        String text = (opp.getTitle() + ". " + opp.getDescription()).toLowerCase(Locale.ROOT);
        Set<String> skills = new LinkedHashSet<>();
        if (opp.getRequiredSkills() != null) skills.addAll(opp.getRequiredSkills());
        for (String skill : SKILL_DICT) {
            String key = skill.toLowerCase(Locale.ROOT);
            // Avoid inferring Java from JavaScript or Git from digital.
            for (int start = text.indexOf(key); start >= 0; start = text.indexOf(key, start + 1)) {
                int end = start + key.length();
                if ((start == 0 || !Character.isLetterOrDigit(text.charAt(start - 1)))
                        && (end == text.length() || !Character.isLetterOrDigit(text.charAt(end)))) {
                    if (skills.stream().noneMatch(skill::equalsIgnoreCase)) skills.add(skill);
                    break;
                }
            }
        }
        opp.setRequiredSkills(new ArrayList<>(skills));
    }

    private String snippetNear(String raw, String term) {
        if (raw == null || raw.isBlank()) return "";
        int idx = raw.toLowerCase(Locale.ROOT).indexOf(term.toLowerCase(Locale.ROOT));
        if (idx < 0) return raw.substring(0, Math.min(110, raw.length()));
        int start = Math.max(0, idx - 35);
        int end = Math.min(raw.length(), idx + term.length() + 55);
        return (start > 0 ? "..." : "") + raw.substring(start, end).trim() + (end < raw.length() ? "..." : "");
    }

    public record EligibilityCheckResult(String status, List<String> reasons) {}
}
