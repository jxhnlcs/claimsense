package dev.claimsense.ml;

import dev.claimsense.ml.SyntheticClaimGenerator.LabelledClaim;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Guarda o modelo treinado e o relatório de avaliação. Aqui ele treina ao subir a aplicação, com dados
 * sintéticos (seed fixa), para a demo funcionar sozinha. Em produção você treinaria offline (ex.: Azure ML),
 * registraria um artefato versionado e o carregaria ou chamaria aqui.
 */
@Component
public class RiskModel {

    public static final long SEED = 42;
    public static final double REVIEW_THRESHOLD = 0.30;
    public static final double SIU_THRESHOLD = 0.70;

    public record Report(String version, int trainSize, ModelEvaluator.Evaluation model,
                         ModelEvaluator.Evaluation naiveRuleBaseline, List<Weight> weights, double bias) {
    }

    public record Weight(String feature, String label, double weight) {
    }

    private static final Logger log = LoggerFactory.getLogger(RiskModel.class);

    private final LogisticRegressionModel model;
    private final Report report;

    public RiskModel() {
        List<LabelledClaim> data = new SyntheticClaimGenerator(SEED).generate(10_000);
        int split = (int) (data.size() * 0.8);
        List<LabelledClaim> train = data.subList(0, split);
        List<LabelledClaim> test = data.subList(split, data.size());

        List<double[]> xs = new ArrayList<>();
        List<Boolean> ys = new ArrayList<>();
        for (LabelledClaim c : train) {
            xs.add(FeatureExtractor.extract(c.claim()));
            ys.add(c.needsReview());
        }
        this.model = LogisticRegressionModel.train(xs, ys, 0.5, 600, 1e-3);

        double[] scores = new double[test.size()];
        double[] naive = new double[test.size()];
        boolean[] labels = new boolean[test.size()];
        for (int i = 0; i < test.size(); i++) {
            double[] x = FeatureExtractor.extract(test.get(i).claim());
            scores[i] = model.predict(x);
            naive[i] = x[0] > Math.log(2) ? 1 : 0; // "sinalizar tudo cobrado a 2x o valor típico"
            labels[i] = test.get(i).needsReview();
        }
        List<Weight> weights = new ArrayList<>();
        double[] w = model.weights();
        for (int j = 0; j < w.length; j++) {
            weights.add(new Weight(FeatureExtractor.FEATURES.get(j).name(), FeatureExtractor.FEATURES.get(j).label(), w[j]));
        }
        this.report = new Report("logreg-v1-seed" + SEED, train.size(),
                ModelEvaluator.evaluate(scores, labels, REVIEW_THRESHOLD, 0.5, SIU_THRESHOLD),
                ModelEvaluator.evaluate(naive, labels, 0.5), weights, model.bias());
        log.info("Modelo de risco {} treinado: AUC no teste={}, AUC da regra simples={}", report.version(),
                String.format("%.3f", report.model().rocAuc()), String.format("%.3f", report.naiveRuleBaseline().rocAuc()));
    }

    public double score(ClaimSnapshot claim) {
        return model.predict(FeatureExtractor.extract(claim));
    }

    public List<LogisticRegressionModel.Contribution> explain(ClaimSnapshot claim) {
        return model.explain(FeatureExtractor.extract(claim));
    }

    public Report report() {
        return report;
    }

    public String version() {
        return report.version();
    }
}
