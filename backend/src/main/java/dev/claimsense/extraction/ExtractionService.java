package dev.claimsense.extraction;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;

/** Documento → desidentificar → extrair (LLM, com fallback determinístico) → validar → reidentificar. */
@Service
public class ExtractionService {

    public record ExtractionResult(String extractor, boolean fallbackUsed, String fallbackReason, int phiRedactions,
                                   String redactedText, Map<String, FieldResult> fields, boolean needsHumanReview) {
    }

    private static final Logger log = LoggerFactory.getLogger(ExtractionService.class);

    private final DocumentExtractor primary;
    private final RegexDocumentExtractor fallback = new RegexDocumentExtractor();
    private final PhiRedactor redactor = new PhiRedactor();
    private final Clock clock;

    public ExtractionService(DocumentExtractor primary, Clock clock) {
        this.primary = primary;
        this.clock = clock;
    }

    public ExtractionResult extract(String documentText) {
        PhiRedactor.Redaction redaction = redactor.redact(documentText);
        DocumentExtractor used = primary;
        String fallbackReason = null;
        ExtractedClaim extracted;
        try {
            extracted = primary.extract(redaction.text());
        } catch (RuntimeException ex) {
            // Nunca logue o texto do documento: pode conter PHI. Logue só o tipo da falha.
            log.warn("Extrator principal {} falhou ({}); usando {}", primary.name(), ex.getClass().getSimpleName(), fallback.name());
            used = fallback;
            fallbackReason = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            extracted = fallback.extract(redaction.text());
        }

        Map<String, FieldResult> fields = new LinkedHashMap<>(
                ExtractionValidator.validate(extracted, redaction.text(), LocalDate.now(clock)));
        FieldResult member = fields.get("memberId");
        fields.put("memberId", new FieldResult(member.field(), redaction.restore(member.value()), member.confidence(),
                member.evidence(), member.issues()));

        boolean needsReview = ExtractionValidator.REQUIRED.stream()
                .anyMatch(f -> fields.get(f).confidence() == FieldResult.Confidence.LOW);
        return new ExtractionResult(used.name(), used != primary, fallbackReason, redaction.removedCount(),
                redaction.text(), fields, needsReview);
    }

    public String primaryName() {
        return primary.name();
    }
}
