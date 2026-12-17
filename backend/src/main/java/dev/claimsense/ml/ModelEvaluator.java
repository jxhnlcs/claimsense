package dev.claimsense.ml;

import java.util.ArrayList;
import java.util.List;

/** Avaliação offline num conjunto de teste separado. Nunca reporte métricas nos dados em que o modelo treinou. */
public final class ModelEvaluator {

    public record ThresholdMetrics(double threshold, long truePositives, long falsePositives, long trueNegatives,
                                   long falseNegatives, double precision, double recall, double f1,
                                   double flaggedRate) {
    }

    public record Evaluation(int testSize, double positiveRate, double rocAuc, double brierScore,
                             List<ThresholdMetrics> thresholds) {
    }

    private ModelEvaluator() {
    }

    public static Evaluation evaluate(double[] scores, boolean[] labels, double... thresholds) {
        List<ThresholdMetrics> metrics = new ArrayList<>();
        for (double t : thresholds) metrics.add(atThreshold(scores, labels, t));
        long positives = 0;
        double brier = 0;
        for (int i = 0; i < labels.length; i++) {
            if (labels[i]) positives++;
            brier += Math.pow(scores[i] - (labels[i] ? 1 : 0), 2);
        }
        return new Evaluation(labels.length, (double) positives / labels.length, rocAuc(scores, labels),
                brier / labels.length, metrics);
    }

    public static ThresholdMetrics atThreshold(double[] scores, boolean[] labels, double t) {
        long tp = 0, fp = 0, tn = 0, fn = 0;
        for (int i = 0; i < scores.length; i++) {
            boolean flagged = scores[i] >= t;
            if (flagged && labels[i]) tp++;
            else if (flagged) fp++;
            else if (labels[i]) fn++;
            else tn++;
        }
        double precision = tp + fp == 0 ? 0 : (double) tp / (tp + fp);
        double recall = tp + fn == 0 ? 0 : (double) tp / (tp + fn);
        double f1 = precision + recall == 0 ? 0 : 2 * precision * recall / (precision + recall);
        return new ThresholdMetrics(t, tp, fp, tn, fn, precision, recall, f1, (double) (tp + fp) / scores.length);
    }

    /**
     * ROC AUC = probabilidade de um positivo aleatório ter score maior que um negativo aleatório
     * (estatística U de Mann-Whitney). Empates contam metade.
     */
    public static double rocAuc(double[] scores, boolean[] labels) {
        long pos = 0, neg = 0;
        double wins = 0;
        List<Double> posScores = new ArrayList<>();
        List<Double> negScores = new ArrayList<>();
        for (int i = 0; i < scores.length; i++) {
            if (labels[i]) { posScores.add(scores[i]); pos++; } else { negScores.add(scores[i]); neg++; }
        }
        if (pos == 0 || neg == 0) return Double.NaN;
        double[] negSorted = negScores.stream().mapToDouble(Double::doubleValue).sorted().toArray();
        for (double p : posScores) {
            int lower = lowerBound(negSorted, p);
            int upper = upperBound(negSorted, p);
            wins += lower + 0.5 * (upper - lower);
        }
        return wins / (pos * (double) neg);
    }

    private static int lowerBound(double[] a, double v) {
        int lo = 0, hi = a.length;
        while (lo < hi) { int m = (lo + hi) >>> 1; if (a[m] < v) lo = m + 1; else hi = m; }
        return lo;
    }

    private static int upperBound(double[] a, double v) {
        int lo = 0, hi = a.length;
        while (lo < hi) { int m = (lo + hi) >>> 1; if (a[m] <= v) lo = m + 1; else hi = m; }
        return lo;
    }
}
