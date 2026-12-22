package com.rahul.jodaan.service;

import com.rahul.jodaan.util.CsvReader;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Manual Multinomial Naive Bayes text classifier implemented in pure Java.
 * Uses Laplace smoothing and log probabilities to prevent floating-point underflow.
 */
public class NaiveBayesClassifier {

    public static class Sample {
        private final String text;
        private final String label; // REAL or FAKE

        public Sample(String text, String label) {
            this.text = text;
            this.label = label;
        }

        public String getText() { return text; }
        public String getLabel() { return label; }
    }

    private final TextPreprocessor preprocessor = new TextPreprocessor();
    private final Map<String, Integer> realWordCounts = new HashMap<>();
    private final Map<String, Integer> fakeWordCounts = new HashMap<>();
    private final Set<String> vocabulary = new HashSet<>();

    private int totalRealWords = 0;
    private int totalFakeWords = 0;
    private int realDocCount = 0;
    private int fakeDocCount = 0;

    // Evaluation metrics on held-out test split
    private double precision;
    private double recall;
    private double f1Score;
    private double accuracy;
    private int trainSize;
    private int testSize;
    private String datasetSource = "Bundled Demo Indian Internship Dataset";

    public void loadAndTrainDefault() {
        List<Sample> samples = loadSamples();
        trainAndEvaluate(samples, 42L);
    }

    public List<Sample> loadSamples() {
        List<Sample> samples = new ArrayList<>();
        try {
            Path external = Paths.get("data/fake_job_postings.csv");
            List<String[]> rows;
            if (Files.exists(external)) {
                rows = CsvReader.readFromFile(external);
                datasetSource = "External data/fake_job_postings.csv";
                samples.addAll(parseExternalDataset(rows));
            } else {
                rows = CsvReader.readFromResource("/com/rahul/jodaan/data/scam_training_data.csv");
                datasetSource = "Bundled Demo CSV (scam_training_data.csv)";
                for (int i = 1; i < rows.size(); i++) {
                    String[] row = rows.get(i);
                    if (row.length >= 2) {
                        String label = row[1].trim().toUpperCase();
                        if ("REAL".equals(label) || "FAKE".equals(label)) {
                            samples.add(new Sample(row[0], label));
                        }
                    }
                }
            }
        } catch (Exception e) {
            // Safe fallback if resource read fails in unusual test runner
            samples.add(new Sample("paid java internship stipend official portal", "REAL"));
            samples.add(new Sample("pay 1570 registration fee via upi immediately", "FAKE"));
            datasetSource = "Fallback Mini Sample";
        }
        return samples;
    }

    private List<Sample> parseExternalDataset(List<String[]> rows) {
        List<Sample> result = new ArrayList<>();
        if (rows.isEmpty()) return result;
        String[] header = rows.get(0);
        int textIdx = -1;
        int fraudIdx = -1;
        for (int i = 0; i < header.length; i++) {
            String h = header[i].trim().toLowerCase();
            if (h.equals("description") || h.equals("text")) textIdx = i;
            if (h.equals("fraudulent") || h.equals("label")) fraudIdx = i;
        }
        if (textIdx == -1) textIdx = 0;
        if (fraudIdx == -1) fraudIdx = header.length - 1;

        for (int i = 1; i < rows.size() && i <= 2000; i++) {
            String[] r = rows.get(i);
            if (r.length > Math.max(textIdx, fraudIdx)) {
                String rawLabel = r[fraudIdx].trim();
                String label = ("1".equals(rawLabel) || "FAKE".equalsIgnoreCase(rawLabel)) ? "FAKE" : "REAL";
                result.add(new Sample(r[textIdx], label));
            }
        }
        return result;
    }

    public void trainAndEvaluate(List<Sample> allSamples, long seed) {
        List<Sample> shuffled = new ArrayList<>(allSamples);
        Collections.shuffle(shuffled, new Random(seed));

        int splitIdx = Math.max(1, (int) Math.floor(shuffled.size() * 0.8));
        if (splitIdx >= shuffled.size() && shuffled.size() > 1) {
            splitIdx = shuffled.size() - 1;
        }

        List<Sample> trainSet = shuffled.subList(0, splitIdx);
        List<Sample> testSet = shuffled.subList(splitIdx, shuffled.size());

        this.trainSize = trainSet.size();
        this.testSize = testSet.size();

        train(trainSet);
        evaluate(testSet);
    }

    public void train(List<Sample> trainSet) {
        realWordCounts.clear();
        fakeWordCounts.clear();
        vocabulary.clear();
        totalRealWords = 0;
        totalFakeWords = 0;
        realDocCount = 0;
        fakeDocCount = 0;

        for (Sample s : trainSet) {
            List<String> tokens = preprocessor.tokenize(s.getText());
            if ("FAKE".equalsIgnoreCase(s.getLabel())) {
                fakeDocCount++;
                for (String token : tokens) {
                    vocabulary.add(token);
                    fakeWordCounts.put(token, fakeWordCounts.getOrDefault(token, 0) + 1);
                    totalFakeWords++;
                }
            } else {
                realDocCount++;
                for (String token : tokens) {
                    vocabulary.add(token);
                    realWordCounts.put(token, realWordCounts.getOrDefault(token, 0) + 1);
                    totalRealWords++;
                }
            }
        }
    }

    /**
     * Returns probability in [0.0, 1.0] that the given text belongs to the FAKE class.
     */
    public double predictFakeProbability(String text) {
        int totalDocs = realDocCount + fakeDocCount;
        if (totalDocs == 0) return 0.5;

        double logPriorReal = Math.log((double) Math.max(1, realDocCount) / totalDocs);
        double logPriorFake = Math.log((double) Math.max(1, fakeDocCount) / totalDocs);

        double logProbReal = logPriorReal;
        double logProbFake = logPriorFake;

        int vocabSize = Math.max(1, vocabulary.size());
        List<String> tokens = preprocessor.tokenize(text);

        for (String token : tokens) {
            int realCount = realWordCounts.getOrDefault(token, 0);
            int fakeCount = fakeWordCounts.getOrDefault(token, 0);

            // Laplace smoothing: (count + 1) / (totalWordsInClass + |V|)
            logProbReal += Math.log((double) (realCount + 1) / (totalRealWords + vocabSize));
            logProbFake += Math.log((double) (fakeCount + 1) / (totalFakeWords + vocabSize));
        }

        // Convert log-odds to normalized probability using log-sum-exp trick
        double maxLog = Math.max(logProbReal, logProbFake);
        double expReal = Math.exp(logProbReal - maxLog);
        double expFake = Math.exp(logProbFake - maxLog);
        return expFake / (expReal + expFake);
    }

    public String predictLabel(String text) {
        return predictFakeProbability(text) >= 0.5 ? "FAKE" : "REAL";
    }

    private void evaluate(List<Sample> testSet) {
        if (testSet.isEmpty()) {
            precision = recall = f1Score = accuracy = 0.0;
            return;
        }
        int tp = 0, fp = 0, fn = 0, tn = 0;
        for (Sample s : testSet) {
            String predicted = predictLabel(s.getText());
            boolean actualFake = "FAKE".equalsIgnoreCase(s.getLabel());
            boolean predFake = "FAKE".equalsIgnoreCase(predicted);

            if (actualFake && predFake) tp++;
            else if (!actualFake && predFake) fp++;
            else if (actualFake && !predFake) fn++;
            else tn++;
        }

        accuracy = (double) (tp + tn) / testSet.size();
        precision = (tp + fp) == 0 ? 0.0 : (double) tp / (tp + fp);
        recall = (tp + fn) == 0 ? 0.0 : (double) tp / (tp + fn);
        f1Score = (precision + recall) == 0 ? 0.0 : (2 * precision * recall) / (precision + recall);
    }

    public double getPrecision() { return precision; }
    public double getRecall() { return recall; }
    public double getF1Score() { return f1Score; }
    public double getAccuracy() { return accuracy; }
    public int getTrainSize() { return trainSize; }
    public int getTestSize() { return testSize; }
    public int getVocabularySize() { return vocabulary.size(); }
    public String getDatasetSource() { return datasetSource; }
}
