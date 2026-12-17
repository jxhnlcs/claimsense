package dev.claimsense.ml;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ModelEvaluatorTest {

    @Test
    void aucIsOneForPerfectRankingAndHalfForTies() {
        boolean[] labels = {false, false, true, true};
        assertThat(ModelEvaluator.rocAuc(new double[]{0.1, 0.2, 0.8, 0.9}, labels)).isEqualTo(1.0);
        assertThat(ModelEvaluator.rocAuc(new double[]{0.5, 0.5, 0.5, 0.5}, labels)).isEqualTo(0.5);
        assertThat(ModelEvaluator.rocAuc(new double[]{0.9, 0.8, 0.2, 0.1}, labels)).isEqualTo(0.0);
    }

    @Test
    void precisionAndRecallAtThreshold() {
        // scores: dois positivos (0.9 sinalizado, 0.4 perdido), dois negativos (0.6 alarme falso, 0.1 ok)
        var m = ModelEvaluator.atThreshold(new double[]{0.9, 0.4, 0.6, 0.1}, new boolean[]{true, true, false, false}, 0.5);
        assertThat(m.truePositives()).isEqualTo(1);
        assertThat(m.falsePositives()).isEqualTo(1);
        assertThat(m.falseNegatives()).isEqualTo(1);
        assertThat(m.precision()).isEqualTo(0.5);
        assertThat(m.recall()).isEqualTo(0.5);
    }
}
