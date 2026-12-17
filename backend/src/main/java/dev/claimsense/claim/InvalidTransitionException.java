package dev.claimsense.claim;

public class InvalidTransitionException extends RuntimeException {
    public InvalidTransitionException(ClaimStatus from, ClaimStatus to) {
        super("O sinistro não pode ir de " + from + " para " + to + "; permitido: " + from.allowedNext());
    }
}
