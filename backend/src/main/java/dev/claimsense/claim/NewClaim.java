package dev.claimsense.claim;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Dados de entrada do sinistro, venham de uma integração EDI/API ou de uma extração de documento revisada. */
public record NewClaim(
        @NotBlank String memberId,
        @NotBlank @Pattern(regexp = "\\d{10}", message = "o NPI deve ter 10 dígitos") String providerNpi,
        @NotBlank String providerName,
        @NotNull @PastOrPresent LocalDate serviceDate,
        @NotBlank @Pattern(regexp = "\\d{5}", message = "o código CPT deve ter 5 dígitos") String procedureCode,
        @NotBlank @Pattern(regexp = "[A-TV-Z][0-9][0-9A-Z](\\.[0-9A-Z]{1,4})?", message = "código CID-10 (ICD-10-CM) inválido") String diagnosisCode,
        @NotNull @DecimalMin(value = "0.01") BigDecimal billedAmount,
        boolean inNetwork,
        String priorAuthNumber) {
}
