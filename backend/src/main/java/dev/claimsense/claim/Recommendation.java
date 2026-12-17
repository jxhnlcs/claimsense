package dev.claimsense.claim;

public enum Recommendation {
    /** Risco baixo, valor baixo, nenhuma regra violada: seguro pagar sem ninguém olhar. */
    AUTO_APPROVE,
    /** Um analista de sinistros precisa olhar. */
    MANUAL_REVIEW,
    /** Sinais fortes de fraude ou pagamento indevido: vai para a unidade de investigação (SIU). */
    SIU_REFERRAL
}
