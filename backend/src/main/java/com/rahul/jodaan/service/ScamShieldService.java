package com.rahul.jodaan.service;

import com.rahul.jodaan.model.ScamResult;
import com.rahul.jodaan.repository.OpportunityRepository;
import com.rahul.jodaan.util.ValidationUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Combines Indian internship scam rules with our manual Naive Bayes classifier.
 */
public class ScamShieldService {

    private static final String FEE = "(?:registration|enrolment|enrollment|training|joining) fees?\\b";
    private static final Pattern WAIVED_FEE = Pattern.compile(
            "\\b(?:no|zero) " + FEE + "|\\b" + FEE
            + "(?: is| are)?(?: *[:=-])? *(?:waived\\b|zero\\b|(?:₹|rs\\.?|inr)? *0+(?:\\.0+)?\\b(?![.,]\\d))");
    private static final Pattern PAYMENT_REQUEST = Pattern.compile(
            "\\b" + FEE + "|seat booking|pay rs|rs\\.? *1570|pay.*upi|phonepe|google pay");
    private static final Pattern HIGH_PAY = Pattern.compile("45000|50000|60000|70000|80000|4000 daily|5000 daily");

    private final NaiveBayesClassifier classifier = new NaiveBayesClassifier();
    private final OpportunityRepository opportunityRepository = new OpportunityRepository();

    public ScamShieldService() {
        classifier.loadAndTrainDefault();
    }

    public ScamResult analyzeAndSave(int userId, String text, String organization,
                                     String feeText, String contactEmail, String salaryText) {
        ScamResult result = analyze(text, organization, feeText, contactEmail, salaryText);
        result.setUserId(userId);
        opportunityRepository.saveScamCheck(result);
        return result;
    }

    public ScamResult analyze(String text, String organization, String feeText,
                              String contactEmail, String salaryText) {
        String safeText = text == null ? "" : text;
        String lower = safeText.toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
        List<String> reasons = new ArrayList<>();
        int score = 0;

        double fee = ValidationUtil.parseDoubleOrDefault(feeText, 0.0);
        double salary = ValidationUtil.parseDoubleOrDefault(salaryText, 0.0);

        // Rule 1: Registration / enrolment / training fee demanded (+35)
        // Ignore only the waived fee, so another payment demand in the same offer still counts.
        if (fee > 0 || PAYMENT_REQUEST.matcher(WAIVED_FEE.matcher(lower).replaceAll(" ")).find()) {
            score += 35;
            reasons.add("(+35) Registration/enrolment/training fee demanded — genuine internships do not charge fees.");
        }

        // Rule 2: Security deposit demanded (+35)
        if (lower.contains("security deposit") || lower.contains("refundable deposit") || lower.contains("caution money")) {
            score += 35;
            reasons.add("(+35) Security deposit or caution money demanded — common scam pattern.");
        }

        // Rule 3: OTP or bank details demanded (+40)
        if (lower.contains("otp") || lower.contains("bank details") || lower.contains("debit card")
                || lower.contains("upi pin") || lower.contains("account number")) {
            score += 40;
            reasons.add("(+40) OTP or bank details requested — never share sensitive financial info!");
        }

        // Rule 4: Personal Gmail/Yahoo contact (+15)
        String emailLower = contactEmail == null ? "" : contactEmail.toLowerCase(Locale.ROOT);
        if (emailLower.endsWith("@gmail.com") || emailLower.endsWith("@yahoo.com")
                || lower.contains("@gmail.com") || lower.contains("@yahoo.com")) {
            score += 15;
            reasons.add("(+15) Uses a personal Gmail/Yahoo address instead of an official company domain.");
        }

        // Rule 5: Unrealistically high salary for fresher (+15)
        if (salary >= 40000 || HIGH_PAY.matcher(lower).find()) {
            score += 15;
            reasons.add("(+15) Unrealistically high stipend/salary offered to a fresher without an interview.");
        }

        // Rule 6: No official website or organization details (+15)
        if ((organization == null || organization.isBlank())
                && !lower.contains(".ac.in") && !lower.contains(".gov.in") && !lower.contains(".org")) {
            score += 15;
            reasons.add("(+15) No verified organization name or official website (.ac.in/.gov.in/company domain) provided.");
        }

        // Rule 7: Pressure to pay immediately (+20)
        if (lower.contains("immediately") || lower.contains("urgent") || lower.contains("within 2 hours")
                || lower.contains("last date today") || lower.contains("limited seats") || lower.contains("fast")) {
            score += 20;
            reasons.add("(+20) Creates artificial urgency to force immediate payment.");
        }

        // Combine with Naive Bayes ML classifier probability
        double mlFakeProb = classifier.predictFakeProbability(safeText);
        if (mlFakeProb >= 0.65) {
            int mlBoost = (int) Math.round(mlFakeProb * 25);
            score += mlBoost;
            reasons.add(String.format("(+%d) Naive Bayes ML Model flagged this text as %.0f%% likely FAKE.",
                    mlBoost, mlFakeProb * 100));
        } else if (mlFakeProb <= 0.35 && score == 0) {
            reasons.add(String.format("Naive Bayes ML Model: %.0f%% REAL pattern (no suspicious keywords found).",
                    (1.0 - mlFakeProb) * 100));
        }

        score = Math.max(0, Math.min(100, score));
        String level = score <= 30 ? "Low" : (score <= 60 ? "Medium" : "High");

        if (reasons.isEmpty()) {
            reasons.add("No major scam red flags detected, though you should still verify on the official portal.");
        }

        ScamResult result = new ScamResult();
        result.setInputText(safeText);
        result.setRiskScore(score);
        result.setRiskLevel(level);
        result.setReasons(reasons);
        result.setMlFakeProbability(mlFakeProb);
        return result;
    }

    public List<ScamResult> getRecentHistory(int userId) {
        return opportunityRepository.findRecentScamChecks(userId);
    }

    public NaiveBayesClassifier getClassifier() {
        return classifier;
    }
}
