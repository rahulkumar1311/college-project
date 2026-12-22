package com.rahul.jodaan.service;

import com.rahul.jodaan.model.AvsarRankPrediction;
import com.rahul.jodaan.model.ImportedOpportunity;
import com.rahul.jodaan.model.MatchRecommendation;
import com.rahul.jodaan.model.ModelRunMetrics;
import com.rahul.jodaan.model.Opportunity;
import com.rahul.jodaan.model.StudentProfile;
import com.rahul.jodaan.repository.SourceRepository;
import com.rahul.jodaan.util.CsvReader;
import com.rahul.jodaan.util.DateFormatter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * AvsarRank — Opportunity Intelligence Engine.
 * Trains and compares Random Forest and Logistic Regression on a stratified 80/20 split,
 * predicts APPLY_NOW / CONSIDER / SKIP with 0-100 score, and enforces Scam Shield override.
 */
public class AvsarRankService {

    private static final String[] CLASSES = {
            AvsarRankPrediction.APPLY_NOW,
            AvsarRankPrediction.CONSIDER,
            AvsarRankPrediction.SKIP
    };

    private final OpportunityMatchingService matchingService = new OpportunityMatchingService();
    private final ScamShieldService scamShieldService = new ScamShieldService();
    private final AvsarRankFeatureExtractor featureExtractor =
            new AvsarRankFeatureExtractor(matchingService, scamShieldService);
    private final SourceRepository sourceRepository = new SourceRepository();

    private final RandomForestClassifier randomForest = new RandomForestClassifier(25, 6, 2);
    private final MulticlassLogisticRegression logisticRegression = new MulticlassLogisticRegression();

    private ModelRunMetrics rfMetrics;
    private ModelRunMetrics lrMetrics;
    private boolean initialized = false;

    public synchronized void ensureTrained() {
        if (initialized) return;
        trainAndEvaluateDefault();
        initialized = true;
    }

    public void trainAndEvaluateDefault() {
        List<double[]> allX = new ArrayList<>();
        List<Integer> allY = new ArrayList<>();
        String sourceLabel = "Curated Demo Training CSV (opportunity_training_data.csv)";

        try {
            List<String[]> rows = CsvReader.readFromResource("/com/rahul/jodaan/data/opportunity_training_data.csv");
            for (int i = 1; i < rows.size(); i++) {
                String[] r = rows.get(i);
                if (r.length >= 21) {
                    double[] x = new double[20];
                    for (int j = 0; j < 20; j++) {
                        x[j] = Double.parseDouble(r[j].trim());
                    }
                    allX.add(x);
                    allY.add(labelToIndex(r[20].trim()));
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Failed to load opportunity_training_data.csv", e);
        }

        // Stratified 80/20 split with fixed seed 42
        List<double[]> trainX = new ArrayList<>();
        List<Integer> trainY = new ArrayList<>();
        List<double[]> testX = new ArrayList<>();
        List<Integer> testY = new ArrayList<>();
        Random rng = new Random(42L);

        for (int c = 0; c < 3; c++) {
            List<Integer> idxList = new ArrayList<>();
            for (int i = 0; i < allY.size(); i++) {
                if (allY.get(i) == c) idxList.add(i);
            }
            Collections.shuffle(idxList, rng);
            int split = Math.max(1, (int) Math.floor(idxList.size() * 0.8));
            for (int k = 0; k < idxList.size(); k++) {
                int idx = idxList.get(k);
                if (k < split) {
                    trainX.add(allX.get(idx));
                    trainY.add(allY.get(idx));
                } else {
                    testX.add(allX.get(idx));
                    testY.add(allY.get(idx));
                }
            }
        }

        randomForest.train(trainX, trainY, 42L);
        logisticRegression.train(trainX, trainY, 250, 0.12);

        rfMetrics = evaluateModel("Random Forest (25 trees, depth 6)", "1.0", sourceLabel,
                allX.size(), trainX.size(), testX, testY, true);
        lrMetrics = evaluateModel("Logistic Regression Baseline", "1.0", sourceLabel,
                allX.size(), trainX.size(), testX, testY, false);

        try {
            sourceRepository.saveModelRun(rfMetrics);
            sourceRepository.saveModelRun(lrMetrics);
        } catch (Exception ignored) {
            // Safe if called in unit test before DB init
        }
    }

    private ModelRunMetrics evaluateModel(String name, String version, String datasetSource,
                                          int totalSize, int trainSize,
                                          List<double[]> testX, List<Integer> testY, boolean isRf) {
        ModelRunMetrics m = new ModelRunMetrics();
        m.setModelName(name);
        m.setModelVersion(version);
        m.setDatasetSource(datasetSource);
        m.setDatasetSize(totalSize);
        m.setTrainSize(trainSize);
        m.setTestSize(testX.size());
        m.setRunAt(LocalDateTime.now().toString());

        int[][] cm = new int[3][3];
        int correct = 0;
        for (int i = 0; i < testX.size(); i++) {
            int pred = isRf ? randomForest.predictClass(testX.get(i)) : logisticRegression.predictClass(testX.get(i));
            int actual = testY.get(i);
            cm[actual][pred]++;
            if (pred == actual) correct++;
        }
        m.setConfusionMatrix(cm);
        m.setAccuracy(testX.isEmpty() ? 0.0 : (double) correct / testX.size());

        double macroF1 = 0.0;
        Map<String, double[]> perClass = new LinkedHashMap<>();
        for (int c = 0; c < 3; c++) {
            int tp = cm[c][c];
            int fp = 0, fn = 0;
            for (int r = 0; r < 3; r++) {
                if (r != c) {
                    fp += cm[r][c];
                    fn += cm[c][r];
                }
            }
            double prec = (tp + fp) == 0 ? 0.0 : (double) tp / (tp + fp);
            double rec = (tp + fn) == 0 ? 0.0 : (double) tp / (tp + fn);
            double f1 = (prec + rec) == 0 ? 0.0 : (2.0 * prec * rec) / (prec + rec);
            perClass.put(CLASSES[c], new double[]{prec, rec, f1});
            macroF1 += f1;
        }
        m.setPerClassMetrics(perClass);
        m.setMacroF1(macroF1 / 3.0);

        if (isRf) {
            double[] imp = randomForest.getFeatureImportances();
            List<Map.Entry<String, Double>> entries = new ArrayList<>();
            for (int i = 0; i < imp.length && i < AvsarRankFeatureExtractor.FEATURE_NAMES.length; i++) {
                entries.add(Map.entry(AvsarRankFeatureExtractor.FEATURE_NAMES[i], imp[i]));
            }
            entries.sort(Map.Entry.<String, Double>comparingByValue().reversed());
            Map<String, Double> sortedImp = new LinkedHashMap<>();
            for (Map.Entry<String, Double> e : entries) {
                sortedImp.put(e.getKey(), e.getValue());
            }
            m.setFeatureImportances(sortedImp);
        }
        return m;
    }

    public AvsarRankPrediction predict(StudentProfile profile, Opportunity opp) {
        ensureTrained();
        return predict(profile, opp, readImportedOpportunities());
    }

    /** Snapshot the source data once so sorting and filtering need no further database calls. */
    public Map<Integer, AvsarRankPrediction> predictAll(StudentProfile profile, List<MatchRecommendation> recommendations) {
        ensureTrained();
        List<ImportedOpportunity> imported = readImportedOpportunities();
        Map<Integer, AvsarRankPrediction> predictions = new LinkedHashMap<>();
        for (MatchRecommendation recommendation : recommendations) {
            Opportunity opportunity = recommendation.getOpportunity();
            predictions.put(opportunity.getId(), predict(profile, opportunity, imported));
        }
        return predictions;
    }

    private List<ImportedOpportunity> readImportedOpportunities() {
        try {
            return sourceRepository.findAllImportedOpportunities();
        } catch (RuntimeException ex) {
            // The optional source registry may be unavailable for offline/demo predictions.
            return List.of();
        }
    }

    private AvsarRankPrediction predict(StudentProfile profile, Opportunity opp, List<ImportedOpportunity> imported) {
        String sourceName = (opp.getSourceName() != null && !opp.getSourceName().isBlank())
                ? opp.getSourceName() : "Jodaan Curated Demo";
        String trustLevel = "High";
        String lastImported = opp.getLastFetchedAt() != null ? opp.getLastFetchedAt() : opp.getDeadline();
        String alsoFoundOn = opp.getAlsoFoundOn();
        int applicants = 180;
        double trustScore = 0.90;

        String normTitle = opp.getTitle() == null ? "" : opp.getTitle().replace("[DEMO] ", "").toLowerCase(Locale.ROOT);
        for (ImportedOpportunity io : imported) {
            if (io.getTitle() != null && !io.getTitle().isBlank() && normTitle.contains(io.getTitle().toLowerCase(Locale.ROOT))) {
                sourceName = io.getSourceName();
                trustLevel = io.getSourceTrustLevel();
                lastImported = io.getImportedAt();
                alsoFoundOn = io.getAlsoFoundOn();
                applicants = io.getApplicantsCount();
                trustScore = "High".equalsIgnoreCase(trustLevel) ? 0.95 : ("Medium".equalsIgnoreCase(trustLevel) ? 0.75 : 0.45);
                break;
            }
        }

        // Extraction adds skills inferred from the description. Include them on the first prediction too.
        EligibilityExtractor extractor = new EligibilityExtractor();
        com.rahul.jodaan.model.OpportunityEligibility el = extractor.extract(opp);
        double[] features = featureExtractor.extract(profile, opp, trustScore, applicants, !"Verify carefully".equalsIgnoreCase(trustLevel));
        double[] probs = randomForest.predictProba(features);

        int scamRisk = (int) Math.round(features[12]);
        boolean scamOverride = scamRisk >= 61;
        boolean isExpired = opp.isClosed();

        EligibilityExtractor.EligibilityCheckResult elCheck = extractor.evaluateStudentEligibility(profile, el, opp);
        opp.setEligibilityStatus(elCheck.status());
        boolean notEligible = "NOT_ELIGIBLE".equalsIgnoreCase(elCheck.status());
        boolean unknownElig = "UNKNOWN".equalsIgnoreCase(elCheck.status());

        int priorityScore;
        String priorityClass;

        if (scamOverride || isExpired) {
            priorityClass = AvsarRankPrediction.SKIP;
            priorityScore = isExpired ? 5 : Math.max(5, 25 - (scamRisk - 60) / 2);
        } else {
            // Expected utility score from class probabilities: APPLY_NOW (100), CONSIDER (60), SKIP (15)
            priorityScore = (int) Math.round(probs[0] * 95.0 + probs[1] * 60.0 + probs[2] * 15.0);
            priorityScore = Math.max(10, Math.min(96, priorityScore));

            if (probs[0] >= probs[1] && probs[0] >= probs[2]) {
                priorityClass = AvsarRankPrediction.APPLY_NOW;
            } else if (probs[1] >= probs[2]) {
                priorityClass = AvsarRankPrediction.CONSIDER;
            } else {
                priorityClass = AvsarRankPrediction.SKIP;
            }

            if (notEligible) {
                priorityClass = AvsarRankPrediction.SKIP;
                priorityScore = Math.min(priorityScore, 35);
            } else if (unknownElig && AvsarRankPrediction.APPLY_NOW.equals(priorityClass)) {
                priorityClass = AvsarRankPrediction.CONSIDER;
                priorityScore = Math.min(priorityScore, 74);
            }
        }

        List<String> reasons = buildReasons(features, opp, scamOverride, scamRisk, sourceName);
        if (notEligible) {
            reasons.add(0, "NOT ELIGIBLE: Hard criteria mismatch — verify before applying.");
        } else if (unknownElig) {
            reasons.add("Eligibility unclear — confirm details on official source.");
        }

        AvsarRankPrediction pred = new AvsarRankPrediction();
        pred.setPriorityClass(priorityClass);
        pred.setPriorityScore(priorityScore);
        pred.setScamOverride(scamOverride);
        pred.setScamRiskScore(scamRisk);
        pred.setReasons(reasons);
        pred.setSourceName(sourceName);
        pred.setSourceTrustLevel(trustLevel);
        pred.setLastImportedAt(lastImported);
        pred.setAlsoFoundOn(alsoFoundOn);
        return pred;
    }

    private List<String> buildReasons(double[] f, Opportunity opp, boolean scamOverride, int scamRisk, String sourceName) {
        List<String> reasons = new ArrayList<>();
        if (scamOverride) {
            reasons.add("SCAM SHIELD OVERRIDE: High scam risk (" + scamRisk + "/100) — do not pay fees or share OTP.");
        }

        int reqCount = (int) f[19];
        int missing = (int) f[1];
        int matched = Math.max(0, reqCount - missing);
        if (reqCount > 0) {
            reasons.add(matched + " of your " + reqCount + " required skills match this role.");
        } else {
            reasons.add("Open to all skill backgrounds.");
        }

        long days = DateFormatter.daysUntil(opp.getDeadline());
        if (opp.isClosed()) {
            reasons.add("Applications are closed.");
        } else if (days == Long.MAX_VALUE) {
            reasons.add("Check the closing date with the organizer.");
        } else if (days == 0) {
            reasons.add("Applications close today.");
        } else if (days <= 7) {
            reasons.add("Applications close in " + days + (days == 1 ? " day." : " days."));
        } else {
            reasons.add("Deadline is " + days + " days away — good preparation window.");
        }

        if (!scamOverride) {
            reasons.add("Scam Shield estimates " + (scamRisk <= 30 ? "low" : "medium")
                    + " risk (" + scamRisk + "/100). Verify the listing on " + sourceName + ".");
        }
        return reasons;
    }

    private int labelToIndex(String label) {
        return switch (label.toUpperCase(Locale.ROOT)) {
            case AvsarRankPrediction.APPLY_NOW -> 0;
            case AvsarRankPrediction.CONSIDER -> 1;
            default -> 2;
        };
    }

    public ModelRunMetrics getRandomForestMetrics() {
        ensureTrained();
        return rfMetrics;
    }

    public ModelRunMetrics getLogisticRegressionMetrics() {
        ensureTrained();
        return lrMetrics;
    }
}
