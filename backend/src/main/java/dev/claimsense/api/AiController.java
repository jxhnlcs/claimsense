package dev.claimsense.api;

import dev.claimsense.extraction.ExtractionEvaluator;
import dev.claimsense.extraction.ExtractionService;
import dev.claimsense.ml.RiskModel;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
public class AiController {

    public record DocumentRequest(@NotBlank @Size(max = 50_000) String text) {
    }

    public record SampleDocument(String id, String title, String text) {
    }

    private final ExtractionService extraction;
    private final ExtractionEvaluator evaluator;
    private final RiskModel riskModel;

    public AiController(ExtractionService extraction, ExtractionEvaluator evaluator, RiskModel riskModel) {
        this.extraction = extraction;
        this.evaluator = evaluator;
        this.riskModel = riskModel;
    }

    /** Extrai os campos de um documento para revisão humana. Nada é gravado. */
    @PostMapping("/documents/extract")
    public ExtractionService.ExtractionResult extract(@Valid @RequestBody DocumentRequest request) {
        return extraction.extract(request.text());
    }

    @GetMapping("/documents/samples")
    public List<SampleDocument> samples() {
        return evaluator.samples().stream().map(s -> new SampleDocument(s.id(), s.title(), s.text())).toList();
    }

    /** Roda o extrator no golden set rotulado e informa a acurácia por campo. */
    @PostMapping("/eval/extraction")
    public ExtractionEvaluator.Report evaluateExtraction() {
        return evaluator.run(extraction);
    }

    @GetMapping("/model")
    public RiskModel.Report model() {
        return riskModel.report();
    }
}
