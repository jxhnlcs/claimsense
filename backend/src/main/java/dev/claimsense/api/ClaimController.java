package dev.claimsense.api;

import dev.claimsense.claim.Claim;
import dev.claimsense.claim.ClaimEvent;
import dev.claimsense.claim.ClaimService;
import dev.claimsense.claim.ClaimStatus;
import dev.claimsense.claim.NewClaim;
import dev.claimsense.reference.ProcedureCatalog;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/claims")
public class ClaimController {

    public record ClaimSummary(Long id, String claimNumber, String providerName, String procedureCode,
                               String procedureDescription, LocalDate serviceDate, BigDecimal billedAmount,
                               ClaimStatus status, Double riskScore, String riskBand, String recommendation,
                               String topFactor) {
        static ClaimSummary of(Claim c) {
            return new ClaimSummary(c.getId(), c.getClaimNumber(), c.getProviderName(), c.getProcedureCode(),
                    describe(c.getProcedureCode()), c.getServiceDate(), c.getBilledAmount(), c.getStatus(),
                    c.getRiskScore(), name(c.getRiskBand()), name(c.getRecommendation()),
                    c.getRiskFactors().isEmpty() ? null : c.getRiskFactors().getFirst().getLabel());
        }
    }

    public record Factor(String feature, String label, double rawValue, double contribution) {
    }

    public record ClaimDetail(Long id, String claimNumber, String memberId, String providerNpi, String providerName,
                              LocalDate serviceDate, Instant receivedAt, long daysToSubmit, String procedureCode,
                              String procedureDescription, Double typicalAmount, String diagnosisCode,
                              BigDecimal billedAmount, boolean inNetwork, String priorAuthNumber,
                              int providerClaims30d, int memberClaims90d, boolean duplicateSuspected,
                              ClaimStatus status, List<ClaimStatus> allowedNext, Double riskScore, String riskBand,
                              String recommendation, String modelVersion, String source, List<Factor> riskFactors) {
        static ClaimDetail of(Claim c) {
            var proc = ProcedureCatalog.find(c.getProcedureCode());
            return new ClaimDetail(c.getId(), c.getClaimNumber(), mask(c.getMemberId()), c.getProviderNpi(),
                    c.getProviderName(), c.getServiceDate(), c.getReceivedAt(), c.daysToSubmit(), c.getProcedureCode(),
                    describe(c.getProcedureCode()), proc.map(ProcedureCatalog.Procedure::typicalAmount).orElse(null),
                    c.getDiagnosisCode(), c.getBilledAmount(), c.isInNetwork(), c.getPriorAuthNumber(),
                    c.getProviderClaims30d(), c.getMemberClaims90d(), c.isDuplicateSuspected(), c.getStatus(),
                    List.copyOf(c.getStatus().allowedNext()), c.getRiskScore(), name(c.getRiskBand()),
                    name(c.getRecommendation()), c.getModelVersion(), c.getSource().name(),
                    c.getRiskFactors().stream().map(f -> new Factor(f.getFeature(), f.getLabel(), f.getRawValue(), f.getContribution())).toList());
        }
    }

    public record DecisionRequest(@NotNull ClaimService.Decision decision, @Size(max = 1000) String note) {
    }

    private final ClaimService service;
    private final Clock clock;

    public ClaimController(ClaimService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    @GetMapping
    public List<ClaimSummary> queue(@RequestParam(required = false) ClaimStatus status) {
        return service.queue(status).stream().map(ClaimSummary::of).toList();
    }

    @GetMapping("/{id}")
    public ClaimDetail get(@PathVariable long id) {
        return ClaimDetail.of(service.get(id));
    }

    @GetMapping("/{id}/events")
    public List<ClaimEvent> events(@PathVariable long id) {
        service.get(id);
        return service.history(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ClaimDetail submit(@Valid @RequestBody NewClaim claim,
                              @RequestParam(defaultValue = "API") Claim.Source source) {
        Claim.Source s = source == Claim.Source.DOCUMENT ? Claim.Source.DOCUMENT : Claim.Source.API;
        return ClaimDetail.of(service.submit(claim, s, Instant.now(clock)));
    }

    @PostMapping("/{id}/decision")
    public ClaimDetail decide(@PathVariable long id, @Valid @RequestBody DecisionRequest request) {
        // Sem autenticação nesta demo: em produção o autor vem do usuário autenticado (OIDC / Entra ID).
        return ClaimDetail.of(service.decide(id, request.decision(), request.note(), "examiner:demo"));
    }

    /** O ID do beneficiário é PHI: mostra só os 4 últimos caracteres na listagem e no detalhe. */
    static String mask(String memberId) {
        if (memberId == null || memberId.length() <= 4) return "****";
        return "*".repeat(memberId.length() - 4) + memberId.substring(memberId.length() - 4);
    }

    private static String describe(String code) {
        return ProcedureCatalog.find(code).map(ProcedureCatalog.Procedure::description).orElse("Procedimento desconhecido");
    }

    private static String name(Enum<?> e) {
        return e == null ? null : e.name();
    }
}
