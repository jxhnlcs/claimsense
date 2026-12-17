package dev.claimsense.claim;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Contribuição de uma feature para o score de risco (em log-odds), guardada para explicabilidade e auditoria. */
@Embeddable
public class RiskFactor {

    @Column(nullable = false)
    private String feature;
    @Column(nullable = false)
    private String label;
    @Column(name = "raw_value", nullable = false)
    private double rawValue;
    @Column(nullable = false)
    private double contribution;

    protected RiskFactor() {
    }

    public RiskFactor(String feature, String label, double rawValue, double contribution) {
        this.feature = feature;
        this.label = label;
        this.rawValue = rawValue;
        this.contribution = contribution;
    }

    public String getFeature() { return feature; }
    public String getLabel() { return label; }
    public double getRawValue() { return rawValue; }
    public double getContribution() { return contribution; }
}
