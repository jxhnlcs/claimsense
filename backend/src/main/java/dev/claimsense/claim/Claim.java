package dev.claimsense.claim;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
public class Claim {

    public enum Source { API, DOCUMENT, SEED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "claim_number", nullable = false, unique = true)
    private String claimNumber;
    @Column(name = "member_id", nullable = false)
    private String memberId;
    @Column(name = "provider_npi", nullable = false)
    private String providerNpi;
    @Column(name = "provider_name", nullable = false)
    private String providerName;
    @Column(name = "service_date", nullable = false)
    private LocalDate serviceDate;
    @Column(name = "received_at", nullable = false)
    private Instant receivedAt;
    @Column(name = "procedure_code", nullable = false)
    private String procedureCode;
    @Column(name = "diagnosis_code", nullable = false)
    private String diagnosisCode;
    @Column(name = "billed_amount", nullable = false)
    private BigDecimal billedAmount;
    @Column(name = "in_network", nullable = false)
    private boolean inNetwork;
    @Column(name = "prior_auth_number")
    private String priorAuthNumber;

    // Features de contexto calculadas na entrada, a partir do histórico de sinistros.
    @Column(name = "provider_claims_30d", nullable = false)
    private int providerClaims30d;
    @Column(name = "member_claims_90d", nullable = false)
    private int memberClaims90d;
    @Column(name = "duplicate_suspected", nullable = false)
    private boolean duplicateSuspected;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ClaimStatus status = ClaimStatus.RECEIVED;

    @Column(name = "risk_score")
    private Double riskScore;
    @Enumerated(EnumType.STRING)
    @Column(name = "risk_band")
    private RiskBand riskBand;
    @Enumerated(EnumType.STRING)
    private Recommendation recommendation;
    @Column(name = "model_version")
    private String modelVersion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Source source;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "claim_risk_factor", joinColumns = @JoinColumn(name = "claim_id"))
    @OrderColumn(name = "position")
    private List<RiskFactor> riskFactors = new ArrayList<>();

    @Version
    private long version;

    protected Claim() {
    }

    public Claim(String claimNumber, String memberId, String providerNpi, String providerName, LocalDate serviceDate,
                 Instant receivedAt, String procedureCode, String diagnosisCode, BigDecimal billedAmount,
                 boolean inNetwork, String priorAuthNumber, Source source) {
        this.claimNumber = claimNumber;
        this.memberId = memberId;
        this.providerNpi = providerNpi;
        this.providerName = providerName;
        this.serviceDate = serviceDate;
        this.receivedAt = receivedAt;
        this.procedureCode = procedureCode;
        this.diagnosisCode = diagnosisCode;
        this.billedAmount = billedAmount;
        this.inNetwork = inNetwork;
        this.priorAuthNumber = priorAuthNumber;
        this.source = source;
    }

    public void applyHistory(int providerClaims30d, int memberClaims90d, boolean duplicateSuspected) {
        this.providerClaims30d = providerClaims30d;
        this.memberClaims90d = memberClaims90d;
        this.duplicateSuspected = duplicateSuspected;
    }

    public void applyScore(double score, RiskBand band, Recommendation recommendation, String modelVersion,
                           List<RiskFactor> factors) {
        this.riskScore = score;
        this.riskBand = band;
        this.recommendation = recommendation;
        this.modelVersion = modelVersion;
        this.riskFactors.clear();
        this.riskFactors.addAll(factors);
    }

    /** Move o sinistro no fluxo; devolve o status anterior para o histórico de auditoria. */
    public ClaimStatus moveTo(ClaimStatus next) {
        if (!status.canMoveTo(next)) {
            throw new InvalidTransitionException(status, next);
        }
        ClaimStatus previous = status;
        status = next;
        return previous;
    }

    public long daysToSubmit() {
        return Math.max(0, java.time.Duration.between(serviceDate.atStartOfDay(java.time.ZoneOffset.UTC).toInstant(), receivedAt).toDays());
    }

    public Long getId() { return id; }
    public String getClaimNumber() { return claimNumber; }
    public String getMemberId() { return memberId; }
    public String getProviderNpi() { return providerNpi; }
    public String getProviderName() { return providerName; }
    public LocalDate getServiceDate() { return serviceDate; }
    public Instant getReceivedAt() { return receivedAt; }
    public String getProcedureCode() { return procedureCode; }
    public String getDiagnosisCode() { return diagnosisCode; }
    public BigDecimal getBilledAmount() { return billedAmount; }
    public boolean isInNetwork() { return inNetwork; }
    public String getPriorAuthNumber() { return priorAuthNumber; }
    public int getProviderClaims30d() { return providerClaims30d; }
    public int getMemberClaims90d() { return memberClaims90d; }
    public boolean isDuplicateSuspected() { return duplicateSuspected; }
    public ClaimStatus getStatus() { return status; }
    public Double getRiskScore() { return riskScore; }
    public RiskBand getRiskBand() { return riskBand; }
    public Recommendation getRecommendation() { return recommendation; }
    public String getModelVersion() { return modelVersion; }
    public Source getSource() { return source; }
    public List<RiskFactor> getRiskFactors() { return riskFactors; }
}
