package com.rahul.jodaan.model;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Evaluation metrics and metadata for a trained AvsarRank ML model run.
 */
public class ModelRunMetrics {
    private String modelName;
    private String modelVersion;
    private String datasetSource;
    private int datasetSize;
    private int trainSize;
    private int testSize;
    private double accuracy;
    private double macroF1;
    private Map<String, double[]> perClassMetrics = new LinkedHashMap<>(); // class -> [precision, recall, f1]
    private int[][] confusionMatrix = new int[3][3];
    private Map<String, Double> featureImportances = new LinkedHashMap<>();
    private String runAt;

    public ModelRunMetrics() {}

    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }

    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }

    public String getDatasetSource() { return datasetSource; }
    public void setDatasetSource(String datasetSource) { this.datasetSource = datasetSource; }

    public int getDatasetSize() { return datasetSize; }
    public void setDatasetSize(int datasetSize) { this.datasetSize = datasetSize; }

    public int getTrainSize() { return trainSize; }
    public void setTrainSize(int trainSize) { this.trainSize = trainSize; }

    public int getTestSize() { return testSize; }
    public void setTestSize(int testSize) { this.testSize = testSize; }

    public double getAccuracy() { return accuracy; }
    public void setAccuracy(double accuracy) { this.accuracy = accuracy; }

    public double getMacroF1() { return macroF1; }
    public void setMacroF1(double macroF1) { this.macroF1 = macroF1; }

    public Map<String, double[]> getPerClassMetrics() { return perClassMetrics; }
    public void setPerClassMetrics(Map<String, double[]> perClassMetrics) { this.perClassMetrics = perClassMetrics; }

    public int[][] getConfusionMatrix() { return confusionMatrix; }
    public void setConfusionMatrix(int[][] confusionMatrix) { this.confusionMatrix = confusionMatrix; }

    public Map<String, Double> getFeatureImportances() { return featureImportances; }
    public void setFeatureImportances(Map<String, Double> featureImportances) { this.featureImportances = featureImportances; }

    public String getRunAt() { return runAt; }
    public void setRunAt(String runAt) { this.runAt = runAt; }
}
