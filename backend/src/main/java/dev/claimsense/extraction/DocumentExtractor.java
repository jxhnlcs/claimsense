package dev.claimsense.extraction;

/** Extrai os campos do sinistro a partir do texto do documento. As implementações recebem texto já desidentificado. */
public interface DocumentExtractor {

    String name();

    ExtractedClaim extract(String redactedText);
}
