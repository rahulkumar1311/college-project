package com.rahul.jodaan.service;

import java.util.List;

/**
 * Pure-Java Multinomial Softmax Logistic Regression baseline for comparison with Random Forest.
 */
public class MulticlassLogisticRegression {

    private final int numClasses = 3;
    private double[][] weights;
    private double[] bias;
    private double[] mean;
    private double[] std;

    public void train(List<double[]> X, List<Integer> y, int epochs, double lr) {
        if (X.isEmpty()) return;
        int d = X.get(0).length;
        int n = X.size();

        mean = new double[d];
        std = new double[d];
        for (double[] row : X) {
            for (int j = 0; j < d; j++) mean[j] += row[j];
        }
        for (int j = 0; j < d; j++) mean[j] /= n;

        for (double[] row : X) {
            for (int j = 0; j < d; j++) {
                double diff = row[j] - mean[j];
                std[j] += diff * diff;
            }
        }
        for (int j = 0; j < d; j++) {
            std[j] = Math.sqrt(std[j] / n);
            if (std[j] < 1e-6) std[j] = 1.0;
        }

        weights = new double[numClasses][d];
        bias = new double[numClasses];

        for (int ep = 0; ep < epochs; ep++) {
            double[][] gradW = new double[numClasses][d];
            double[] gradB = new double[numClasses];

            for (int i = 0; i < n; i++) {
                double[] probs = predictProba(X.get(i));
                int target = y.get(i);
                for (int c = 0; c < numClasses; c++) {
                    double err = probs[c] - (c == target ? 1.0 : 0.0);
                    gradB[c] += err;
                    for (int j = 0; j < d; j++) {
                        double xNorm = (X.get(i)[j] - mean[j]) / std[j];
                        gradW[c][j] += err * xNorm;
                    }
                }
            }

            for (int c = 0; c < numClasses; c++) {
                bias[c] -= lr * (gradB[c] / n);
                for (int j = 0; j < d; j++) {
                    weights[c][j] -= lr * (gradW[c][j] / n + 0.01 * weights[c][j]);
                }
            }
        }
    }

    public double[] predictProba(double[] rawFeatures) {
        double[] logits = new double[numClasses];
        double maxLogit = Double.NEGATIVE_INFINITY;
        for (int c = 0; c < numClasses; c++) {
            double z = bias[c];
            for (int j = 0; j < rawFeatures.length; j++) {
                double xNorm = (rawFeatures[j] - mean[j]) / std[j];
                z += weights[c][j] * xNorm;
            }
            logits[c] = z;
            if (z > maxLogit) maxLogit = z;
        }

        double sumExp = 0.0;
        double[] probs = new double[numClasses];
        for (int c = 0; c < numClasses; c++) {
            probs[c] = Math.exp(logits[c] - maxLogit);
            sumExp += probs[c];
        }
        for (int c = 0; c < numClasses; c++) probs[c] /= sumExp;
        return probs;
    }

    public int predictClass(double[] rawFeatures) {
        double[] p = predictProba(rawFeatures);
        int best = 0;
        for (int c = 1; c < numClasses; c++) {
            if (p[c] > p[best]) best = c;
        }
        return best;
    }
}
