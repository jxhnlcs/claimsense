package dev.claimsense.ml;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Regressão logística binária com padronização das features e regularização L2, treinada por gradiente
 * descendente em lote. Escolha proposital: num setor regulado, um modelo em que cada score se decompõe em
 * contribuições por feature é mais fácil de defender para auditores do que uma caixa-preta.
 */
public final class LogisticRegressionModel {

    public record Contribution(int index, double rawValue, double contribution) {
    }

    private final double[] mean;
    private final double[] std;
    private final double[] weights;
    private final double bias;

    private LogisticRegressionModel(double[] mean, double[] std, double[] weights, double bias) {
        this.mean = mean;
        this.std = std;
        this.weights = weights;
        this.bias = bias;
    }

    public static LogisticRegressionModel train(List<double[]> xs, List<Boolean> ys, double learningRate,
                                                int epochs, double l2) {
        int n = xs.size();
        int d = xs.getFirst().length;
        double[] mean = new double[d];
        double[] std = new double[d];
        for (double[] x : xs) for (int j = 0; j < d; j++) mean[j] += x[j] / n;
        for (double[] x : xs) for (int j = 0; j < d; j++) std[j] += Math.pow(x[j] - mean[j], 2) / n;
        for (int j = 0; j < d; j++) std[j] = Math.sqrt(std[j]) < 1e-9 ? 1 : Math.sqrt(std[j]);

        double[][] z = new double[n][d];
        for (int i = 0; i < n; i++) for (int j = 0; j < d; j++) z[i][j] = (xs.get(i)[j] - mean[j]) / std[j];

        double[] w = new double[d];
        double b = 0;
        for (int epoch = 0; epoch < epochs; epoch++) {
            double[] gw = new double[d];
            double gb = 0;
            for (int i = 0; i < n; i++) {
                double err = sigmoid(dot(w, z[i]) + b) - (ys.get(i) ? 1 : 0);
                for (int j = 0; j < d; j++) gw[j] += err * z[i][j];
                gb += err;
            }
            for (int j = 0; j < d; j++) w[j] -= learningRate * (gw[j] / n + l2 * w[j]);
            b -= learningRate * gb / n;
        }
        return new LogisticRegressionModel(mean, std, w, b);
    }

    public double predict(double[] x) {
        double logit = bias;
        for (int j = 0; j < x.length; j++) logit += weights[j] * (x[j] - mean[j]) / std[j];
        return sigmoid(logit);
    }

    /**
     * Contribuição de cada feature em log-odds, relativa a um sinistro médio (todas as features na média).
     * Positivo empurra o score para cima. Soma das contribuições + bias = o logit do sinistro.
     */
    public List<Contribution> explain(double[] x) {
        List<Contribution> out = new ArrayList<>();
        for (int j = 0; j < x.length; j++) {
            out.add(new Contribution(j, x[j], weights[j] * (x[j] - mean[j]) / std[j]));
        }
        out.sort(Comparator.comparingDouble((Contribution c) -> Math.abs(c.contribution())).reversed());
        return out;
    }

    public double[] weights() { return weights.clone(); }
    public double bias() { return bias; }

    static double sigmoid(double v) {
        return 1 / (1 + Math.exp(-v));
    }

    private static double dot(double[] a, double[] b) {
        double s = 0;
        for (int i = 0; i < a.length; i++) s += a[i] * b[i];
        return s;
    }
}
