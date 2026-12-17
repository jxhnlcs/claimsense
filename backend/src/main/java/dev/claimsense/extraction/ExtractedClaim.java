package dev.claimsense.extraction;

import com.fasterxml.jackson.annotation.JsonPropertyDescription;

import java.util.List;

/**
 * Schema de saída estruturada da extração. O JSON schema que o LLM deve seguir é gerado a partir deste
 * record, então a resposta vira campos tipados em vez de texto livre a ser garimpado.
 * (As descrições abaixo ficam em inglês: são instruções para o modelo, e os documentos são dos EUA.)
 */
public record ExtractedClaim(
        @JsonPropertyDescription("Member / subscriber ID exactly as written (may be a placeholder such as [MEMBER_ID_1]); empty string if absent")
        String memberId,
        @JsonPropertyDescription("Rendering or billing provider name; empty string if absent")
        String providerName,
        @JsonPropertyDescription("10-digit provider NPI; empty string if absent")
        String providerNpi,
        @JsonPropertyDescription("Date of service in ISO format YYYY-MM-DD; empty string if absent")
        String serviceDate,
        @JsonPropertyDescription("5-digit CPT procedure code exactly as written; never infer one from the description; empty string if absent")
        String procedureCode,
        @JsonPropertyDescription("Primary ICD-10-CM diagnosis code exactly as written; empty string if absent")
        String diagnosisCode,
        @JsonPropertyDescription("Total billed charges in USD as a number; 0 if absent")
        double billedAmount,
        @JsonPropertyDescription("'in-network', 'out-of-network', or empty string if the document does not say")
        String networkStatus,
        @JsonPropertyDescription("Prior authorization number; empty string if absent")
        String priorAuthNumber,
        @JsonPropertyDescription("One entry per non-empty field above, with the verbatim text it came from")
        List<Evidence> evidence) {

    public record Evidence(
            @JsonPropertyDescription("Field name, e.g. procedureCode")
            String field,
            @JsonPropertyDescription("Verbatim quote from the document (max ~120 characters) that contains the value")
            String quote) {
    }
}
