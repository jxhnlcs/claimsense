package dev.claimsense.claim;

public enum RiskBand {
    LOW, MEDIUM, HIGH;

    public static RiskBand of(double probability) {
        if (probability >= 0.70) return HIGH;
        if (probability >= 0.30) return MEDIUM;
        return LOW;
    }
}
