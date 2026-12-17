package dev.claimsense.ml;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class RiskModelTest {

    private final RiskModel model = new RiskModel();

    @Test
    void beatsTheNaiveRuleOnHeldOutData() {
        RiskModel.Report r = model.report();
        assertThat(r.model().rocAuc()).isGreaterThan(0.78);
        assertThat(r.model().rocAuc()).isGreaterThan(r.naiveRuleBaseline().rocAuc() + 0.05);
    }

    @Test
    void contributionsAddUpToTheScore() {
        ClaimSnapshot claim = new ClaimSnapshot("29881", "F41.1", 9000, false, false,
                LocalDate.of(2026, 3, 7), 90, 200, 2, false);
        double logit = model.report().bias() + model.explain(claim).stream()
                .mapToDouble(LogisticRegressionModel.Contribution::contribution).sum();
        assertThat(1 / (1 + Math.exp(-logit))).isCloseTo(model.score(claim), within(1e-9));
    }

    @Test
    void suspiciousClaimScoresHigherThanRoutineOne() {
        ClaimSnapshot routine = new ClaimSnapshot("99213", "I10", 128, true, true,
                LocalDate.of(2026, 3, 4), 3, 18, 1, false);
        ClaimSnapshot suspicious = new ClaimSnapshot("29881", "F41.1", 14_000, false, false,
                LocalDate.of(2026, 3, 7), 120, 240, 20, true);
        assertThat(model.score(routine)).isLessThan(RiskModel.REVIEW_THRESHOLD);
        assertThat(model.score(suspicious)).isGreaterThan(RiskModel.SIU_THRESHOLD);
        assertThat(model.explain(suspicious).getFirst().contribution()).isPositive();
    }
}
