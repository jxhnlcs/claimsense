package dev.claimsense.extraction;

import org.junit.jupiter.api.Test;

import java.time.Clock;

import static org.assertj.core.api.Assertions.assertThat;

/** Trava os números da linha de base no golden set: a régua que qualquer mudança de prompt/modelo precisa superar. */
class RegexBaselineEvalTest {

    @Test
    void baselineHandlesCleanFormsButNotFreeText() {
        var service = new ExtractionService(new RegexDocumentExtractor(), Clock.systemUTC());
        var report = new ExtractionEvaluator().run(service);

        assertThat(report.documents()).isEqualTo(6);
        var bySample = report.samples().stream()
                .collect(java.util.stream.Collectors.toMap(ExtractionEvaluator.SampleResult::id, s -> s));
        assertThat(bySample.get("01-cms1500-office-visit").mismatches()).isEmpty();
        assertThat(bySample.get("03-provider-letter").mismatches()).isNotEmpty();
        assertThat(report.fieldAccuracy()).isBetween(0.5, 0.95);
        System.out.printf("regex: acurácia por campo %.2f, documentos 100%% corretos %.2f, por campo %s%n",
                report.fieldAccuracy(), report.documentExactMatch(), report.accuracyByField());
    }
}
