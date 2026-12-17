package dev.claimsense.claim;

import java.util.EnumSet;
import java.util.Set;

/**
 * Fluxo do sinistro. As transições são explícitas: um movimento inválido (ex.: aprovar um sinistro já
 * negado) falha de forma visível em vez de corromper o histórico de auditoria em silêncio.
 */
public enum ClaimStatus {
    RECEIVED,
    AUTO_APPROVED,
    IN_REVIEW,
    SIU_REFERRAL,
    PENDING_INFO,
    APPROVED,
    DENIED;

    public Set<ClaimStatus> allowedNext() {
        return switch (this) {
            case RECEIVED -> EnumSet.of(AUTO_APPROVED, IN_REVIEW, SIU_REFERRAL);
            case IN_REVIEW, SIU_REFERRAL -> EnumSet.of(APPROVED, DENIED, PENDING_INFO);
            case PENDING_INFO -> EnumSet.of(IN_REVIEW, APPROVED, DENIED);
            case AUTO_APPROVED, APPROVED, DENIED -> EnumSet.noneOf(ClaimStatus.class);
        };
    }

    public boolean canMoveTo(ClaimStatus next) {
        return allowedNext().contains(next);
    }
}
