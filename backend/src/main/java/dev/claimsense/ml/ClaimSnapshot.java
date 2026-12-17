package dev.claimsense.ml;

import dev.claimsense.claim.Claim;

import java.time.LocalDate;

/** Os dados do sinistro que o modelo usa, separados do JPA para treino e uso em produção passarem pelo mesmo código. */
public record ClaimSnapshot(
        String procedureCode,
        String diagnosisCode,
        double billedAmount,
        boolean inNetwork,
        boolean hasPriorAuth,
        LocalDate serviceDate,
        long daysToSubmit,
        int providerClaims30d,
        int memberClaims90d,
        boolean duplicateSuspected) {

    public static ClaimSnapshot of(Claim c) {
        return new ClaimSnapshot(c.getProcedureCode(), c.getDiagnosisCode(), c.getBilledAmount().doubleValue(),
                c.isInNetwork(), c.getPriorAuthNumber() != null && !c.getPriorAuthNumber().isBlank(),
                c.getServiceDate(), c.daysToSubmit(), c.getProviderClaims30d(), c.getMemberClaims90d(),
                c.isDuplicateSuspected());
    }
}
