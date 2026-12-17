package dev.claimsense.extraction;

import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * Avaliação da extração num golden set. Cada documento de exemplo tem um gabarito rotulado à mão
 * (eval/NN-nome.expected). A acurácia por campo mostra quais campos o extrator erra, e se uma mudança de
 * prompt ou de modelo melhorou ou piorou as coisas antes de chegar à produção.
 */
@Component
public class ExtractionEvaluator {

    public record Sample(String id, String title, String text, Map<String, String> expected) {
    }

    public record SampleResult(String id, String extractor, int correct, int total, Map<String, String[]> mismatches,
                               boolean needsHumanReview) {
    }

    public record Report(String extractor, int documents, double fieldAccuracy, double documentExactMatch,
                         Map<String, Double> accuracyByField, List<SampleResult> samples) {
    }

    private final List<Sample> samples;

    public ExtractionEvaluator() {
        this.samples = loadSamples();
    }

    public List<Sample> samples() {
        return samples;
    }

    public Report run(ExtractionService service) {
        Map<String, int[]> byField = new LinkedHashMap<>();
        List<SampleResult> results = new ArrayList<>();
        int correctTotal = 0, fieldTotal = 0, exact = 0;
        String extractor = service.primaryName();
        for (Sample s : samples) {
            ExtractionService.ExtractionResult r = service.extract(s.text());
            extractor = r.extractor();
            int correct = 0;
            Map<String, String[]> mismatches = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : s.expected().entrySet()) {
                String got = r.fields().get(e.getKey()).value();
                boolean ok = normalize(got).equals(normalize(e.getValue()));
                byField.computeIfAbsent(e.getKey(), k -> new int[2]);
                byField.get(e.getKey())[1]++;
                if (ok) {
                    correct++;
                    byField.get(e.getKey())[0]++;
                } else {
                    mismatches.put(e.getKey(), new String[]{e.getValue(), got});
                }
            }
            correctTotal += correct;
            fieldTotal += s.expected().size();
            if (mismatches.isEmpty()) exact++;
            results.add(new SampleResult(s.id(), r.extractor(), correct, s.expected().size(), mismatches, r.needsHumanReview()));
        }
        Map<String, Double> accuracy = new LinkedHashMap<>();
        byField.forEach((k, v) -> accuracy.put(k, (double) v[0] / v[1]));
        return new Report(extractor, samples.size(), (double) correctTotal / fieldTotal, (double) exact / samples.size(),
                accuracy, results);
    }

    private static String normalize(String s) {
        return s == null ? "" : s.trim().toLowerCase(Locale.ROOT);
    }

    private static List<Sample> loadSamples() {
        try {
            Resource[] docs = new PathMatchingResourcePatternResolver().getResources("classpath:eval/*.txt");
            Arrays.sort(docs, Comparator.comparing(Resource::getFilename));
            List<Sample> out = new ArrayList<>();
            for (Resource doc : docs) {
                String id = doc.getFilename().replace(".txt", "");
                String text = doc.getContentAsString(StandardCharsets.UTF_8);
                Properties expected = new Properties();
                try (var in = doc.createRelative(id + ".expected").getInputStream()) {
                    expected.load(new java.io.InputStreamReader(in, StandardCharsets.UTF_8));
                }
                Map<String, String> map = new LinkedHashMap<>();
                String title = expected.getProperty("_title", id);
                for (String field : ExtractionValidator.REQUIRED) map.put(field, expected.getProperty(field, ""));
                map.put("networkStatus", expected.getProperty("networkStatus", ""));
                map.put("priorAuthNumber", expected.getProperty("priorAuthNumber", ""));
                out.add(new Sample(id, title, text, map));
            }
            return List.copyOf(out);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
