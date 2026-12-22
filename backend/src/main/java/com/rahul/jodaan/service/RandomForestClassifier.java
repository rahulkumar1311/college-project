package com.rahul.jodaan.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Pure-Java Random Forest classifier using CART decision trees, bootstrap sampling,
 * random feature subsets at each split, Gini impurity, and feature importance tracking.
 */
public class RandomForestClassifier {

    private static class Node {
        int featureIndex = -1;
        double threshold = 0.0;
        Node left;
        Node right;
        double[] classProbs; // non-null for leaf
    }

    private final int numTrees;
    private final int maxDepth;
    private final int minSamplesLeaf;
    private final int numClasses = 3;
    private final List<Node> trees = new ArrayList<>();
    private double[] featureImportances;

    public RandomForestClassifier(int numTrees, int maxDepth, int minSamplesLeaf) {
        this.numTrees = numTrees;
        this.maxDepth = maxDepth;
        this.minSamplesLeaf = minSamplesLeaf;
    }

    public void train(List<double[]> X, List<Integer> y, long seed) {
        trees.clear();
        if (X.isEmpty()) return;
        int numFeatures = X.get(0).length;
        featureImportances = new double[numFeatures];
        int mTry = Math.max(2, (int) Math.round(Math.sqrt(numFeatures)));
        Random rng = new Random(seed);

        for (int t = 0; t < numTrees; t++) {
            List<double[]> bootX = new ArrayList<>(X.size());
            List<Integer> bootY = new ArrayList<>(X.size());
            for (int i = 0; i < X.size(); i++) {
                int idx = rng.nextInt(X.size());
                bootX.add(X.get(idx));
                bootY.add(y.get(idx));
            }
            Node root = buildTree(bootX, bootY, 0, mTry, numFeatures, rng);
            trees.add(root);
        }

        // Normalize feature importances
        double sum = 0.0;
        for (double v : featureImportances) sum += v;
        if (sum > 0) {
            for (int i = 0; i < featureImportances.length; i++) {
                featureImportances[i] /= sum;
            }
        }
    }

    public double[] predictProba(double[] features) {
        double[] avg = new double[numClasses];
        if (trees.isEmpty()) {
            avg[1] = 1.0;
            return avg;
        }
        for (Node tree : trees) {
            double[] p = traverse(tree, features);
            for (int c = 0; c < numClasses; c++) avg[c] += p[c];
        }
        for (int c = 0; c < numClasses; c++) avg[c] /= trees.size();
        return avg;
    }

    public int predictClass(double[] features) {
        double[] p = predictProba(features);
        int best = 0;
        for (int c = 1; c < numClasses; c++) {
            if (p[c] > p[best]) best = c;
        }
        return best;
    }

    public double[] getFeatureImportances() {
        return featureImportances == null ? new double[0] : featureImportances.clone();
    }

    private double[] traverse(Node node, double[] features) {
        if (node.classProbs != null) return node.classProbs;
        if (features[node.featureIndex] <= node.threshold) {
            return traverse(node.left, features);
        }
        return traverse(node.right, features);
    }

    private Node buildTree(List<double[]> X, List<Integer> y, int depth, int mTry, int numFeatures, Random rng) {
        double[] probs = computeClassProbs(y);
        double currentGini = gini(y);

        if (depth >= maxDepth || X.size() < minSamplesLeaf * 2 || currentGini <= 1e-6) {
            Node leaf = new Node();
            leaf.classProbs = probs;
            return leaf;
        }

        List<Integer> featIndices = new ArrayList<>(numFeatures);
        for (int i = 0; i < numFeatures; i++) featIndices.add(i);
        Collections.shuffle(featIndices, rng);

        int bestFeat = -1;
        double bestThresh = 0.0;
        double bestGain = 0.0;

        int checkCount = Math.min(mTry, numFeatures);
        for (int k = 0; k < checkCount; k++) {
            int f = featIndices.get(k);
            // Sample candidate thresholds from values in this node
            for (int i = 0; i < X.size(); i++) {
                double thresh = X.get(i)[f];
                int leftCount = 0;
                int[] leftCounts = new int[numClasses];
                int[] rightCounts = new int[numClasses];

                for (int j = 0; j < X.size(); j++) {
                    int cls = y.get(j);
                    if (X.get(j)[f] <= thresh) {
                        leftCount++;
                        leftCounts[cls]++;
                    } else {
                        rightCounts[cls]++;
                    }
                }
                int rightCount = X.size() - leftCount;
                if (leftCount < minSamplesLeaf || rightCount < minSamplesLeaf) continue;

                double leftGini = giniFromCounts(leftCounts, leftCount);
                double rightGini = giniFromCounts(rightCounts, rightCount);
                double weightedGini = (leftCount * leftGini + rightCount * rightGini) / X.size();
                double gain = currentGini - weightedGini;

                if (gain > bestGain) {
                    bestGain = gain;
                    bestFeat = f;
                    bestThresh = thresh;
                }
            }
        }

        if (bestFeat == -1 || bestGain <= 1e-6) {
            Node leaf = new Node();
            leaf.classProbs = probs;
            return leaf;
        }

        featureImportances[bestFeat] += bestGain * X.size();

        List<double[]> leftX = new ArrayList<>();
        List<Integer> leftY = new ArrayList<>();
        List<double[]> rightX = new ArrayList<>();
        List<Integer> rightY = new ArrayList<>();

        for (int i = 0; i < X.size(); i++) {
            if (X.get(i)[bestFeat] <= bestThresh) {
                leftX.add(X.get(i));
                leftY.add(y.get(i));
            } else {
                rightX.add(X.get(i));
                rightY.add(y.get(i));
            }
        }

        Node node = new Node();
        node.featureIndex = bestFeat;
        node.threshold = bestThresh;
        node.left = buildTree(leftX, leftY, depth + 1, mTry, numFeatures, rng);
        node.right = buildTree(rightX, rightY, depth + 1, mTry, numFeatures, rng);
        return node;
    }

    private double[] computeClassProbs(List<Integer> y) {
        double[] probs = new double[numClasses];
        if (y.isEmpty()) return probs;
        for (int c : y) probs[c]++;
        for (int c = 0; c < numClasses; c++) probs[c] /= y.size();
        return probs;
    }

    private double gini(List<Integer> y) {
        if (y.isEmpty()) return 0.0;
        int[] counts = new int[numClasses];
        for (int c : y) counts[c]++;
        return giniFromCounts(counts, y.size());
    }

    private double giniFromCounts(int[] counts, int total) {
        if (total == 0) return 0.0;
        double sumSq = 0.0;
        for (int c : counts) {
            double p = (double) c / total;
            sumSq += p * p;
        }
        return 1.0 - sumSq;
    }
}
