package dev.claimsense.claim;

import dev.claimsense.ml.ClaimSnapshot;
import dev.claimsense.ml.FeatureExtractor;
import dev.claimsense.ml.LogisticRegressionModel.Contribution;
import dev.claimsense.ml.RiskModel;
import dev.claimsense.reference.ProcedureCatalog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class ClaimService {

    public enum Decision { APPROVE, DENY, REQUEST_INFO }

    static final BigDecimal AUTO_APPROVE_LIMIT = new BigDecimal("1000");

    private final ClaimRepository claims;
    private final ClaimEventRepository events;
    private final RiskModel riskModel;
    private final Clock clock;
    private final AtomicLong sequence = new AtomicLong(System.currentTimeMillis() % 1_000_000);

    public ClaimService(ClaimRepository claims, ClaimEventRepository events, RiskModel riskModel, Clock clock) {
        this.claims = claims;
        this.events = events;
        this.riskModel = riskModel;
        this.clock = clock;
    }

    @Transactional
    public Claim submit(NewClaim in, Claim.Source source, Instant receivedAt) {
        Claim claim = new Claim(nextClaimNumber(), in.memberId().trim(), in.providerNpi(), in.providerName().trim(),
                in.serviceDate(), receivedAt, in.procedureCode(), in.diagnosisCode().toUpperCase(), in.billedAmount(),
                in.inNetwork(), blankToNull(in.priorAuthNumber()), source);

        // Features de contexto do histórico, calculadas antes de gravar este sinistro.
        claim.applyHistory(
                (int) claims.countByProviderNpiAndServiceDateBetween(in.providerNpi(), in.serviceDate().minusDays(30), in.serviceDate()),
                (int) claims.countByMemberIdAndServiceDateBetween(claim.getMemberId(), in.serviceDate().minusDays(90), in.serviceDate()),
                claims.existsByMemberIdAndProcedureCodeAndServiceDate(claim.getMemberId(), in.procedureCode(), in.serviceDate()));
        claims.save(claim);
        record(claim, ClaimEvent.Type.RECEIVED, "intake:" + source.name().toLowerCase(), null, ClaimStatus.RECEIVED, null);

        score(claim);
        ClaimStatus next = switch (claim.getRecommendation()) {
            case AUTO_APPROVE -> ClaimStatus.AUTO_APPROVED;
            case MANUAL_REVIEW -> ClaimStatus.IN_REVIEW;
            case SIU_REFERRAL -> ClaimStatus.SIU_REFERRAL;
        };
        ClaimStatus previous = claim.moveTo(next);
        record(claim, ClaimEvent.Type.ROUTED, "system", previous, next, "Roteado pela recomendação " + claim.getRecommendation());
        return claim;
    }

    private void score(Claim claim) {
        ClaimSnapshot snapshot = ClaimSnapshot.of(claim);
        double score = riskModel.score(snapshot);
        RiskBand band = RiskBand.of(score);
        List<RiskFactor> factors = riskModel.explain(snapshot).stream()
                .map(this::toFactor)
                .toList();
        claim.applyScore(score, band, recommend(claim, band, snapshot), riskModel.version(), factors);
        record(claim, ClaimEvent.Type.SCORED, "model:" + riskModel.version(), null, null,
                String.format("score=%.3f band=%s", score, band));
    }

    /** Regras de negócio por cima do modelo: o modelo ordena, a política decide o que é seguro automatizar. */
    static Recommendation recommend(Claim claim, RiskBand band, ClaimSnapshot snapshot) {
        double[] x = FeatureExtractor.extract(snapshot);
        boolean missingAuth = x[2] > 0;
        boolean mismatch = x[7] > 0;
        if (band == RiskBand.HIGH || claim.isDuplicateSuspected()) {
            return Recommendation.SIU_REFERRAL;
        }
        boolean knownProcedure = ProcedureCatalog.find(claim.getProcedureCode()).isPresent();
        if (band == RiskBand.LOW && knownProcedure && !missingAuth && !mismatch
                && claim.getBilledAmount().compareTo(AUTO_APPROVE_LIMIT) < 0) {
            return Recommendation.AUTO_APPROVE;
        }
        return Recommendation.MANUAL_REVIEW;
    }

    @Transactional
    public Claim decide(long id, Decision decision, String note, String actor) {
        Claim claim = get(id);
        ClaimStatus target = switch (decision) {
            case APPROVE -> ClaimStatus.APPROVED;
            case DENY -> ClaimStatus.DENIED;
            case REQUEST_INFO -> ClaimStatus.PENDING_INFO;
        };
        if (decision == Decision.DENY && (note == null || note.isBlank())) {
            throw new IllegalArgumentException("Uma negativa precisa de motivo (ele vai na notificação ao beneficiário).");
        }
        ClaimStatus previous = claim.moveTo(target);
        record(claim, ClaimEvent.Type.DECISION, actor, previous, target, note);
        return claim;
    }

    @Transactional(readOnly = true)
    public Claim get(long id) {
        Claim claim = claims.findById(id).orElseThrow(() -> new NoSuchElementException("Sinistro " + id + " não encontrado"));
        claim.getRiskFactors().size(); // carrega a coleção lazy dentro da transação
        return claim;
    }

    @Transactional(readOnly = true)
    public List<Claim> queue(ClaimStatus status) {
        return claims.findQueue(status);
    }

    @Transactional(readOnly = true)
    public List<ClaimEvent> history(long id) {
        return events.findByClaimIdOrderByOccurredAtAscIdAsc(id);
    }

    private RiskFactor toFactor(Contribution c) {
        FeatureExtractor.Feature f = FeatureExtractor.FEATURES.get(c.index());
        return new RiskFactor(f.name(), f.label(), c.rawValue(), c.contribution());
    }

    private void record(Claim claim, ClaimEvent.Type type, String actor, ClaimStatus from, ClaimStatus to, String note) {
        events.save(new ClaimEvent(claim.getId(), Instant.now(clock), type, actor, from, to, note));
    }

    private String nextClaimNumber() {
        return "CLM-" + String.format("%07d", sequence.incrementAndGet());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
