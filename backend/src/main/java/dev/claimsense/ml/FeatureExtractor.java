package dev.claimsense.ml;

import dev.claimsense.reference.ProcedureCatalog;
import dev.claimsense.reference.ProcedureCatalog.Procedure;

import java.time.DayOfWeek;
import java.util.List;

/**
 * Feature engineering: transforma os dados brutos do sinistro em números que um modelo linear consegue usar.
 * Contagens e valores assimétricos passam por log, para um valor extremo não dominar o resto.
 */
public final class FeatureExtractor {

    public record Feature(String name, String label) {
    }

    public static final List<Feature> FEATURES = List.of(
            new Feature("log_amount_ratio", "Valor cobrado vs. típico do procedimento"),
            new Feature("out_of_network", "Prestador fora da rede"),
            new Feature("missing_prior_auth", "Autorização prévia exigida e ausente"),
            new Feature("log_days_to_submit", "Dias entre o atendimento e o envio"),
            new Feature("log_provider_volume_30d", "Volume de sinistros do prestador (30 dias)"),
            new Feature("log_member_claims_90d", "Frequência de sinistros do beneficiário (90 dias)"),
            new Feature("weekend_service", "Atendimento no fim de semana"),
            new Feature("dx_px_mismatch", "Diagnóstico não justifica o procedimento"),
            new Feature("duplicate_suspected", "Mesmo beneficiário, procedimento e data já cobrados"));

    private FeatureExtractor() {
    }

    public static boolean requiresPriorAuth(Procedure p) {
        return p.category().equals("SURGERY") || (p.category().equals("IMAGING") && p.typicalAmount() >= 500);
    }

    public static double[] extract(ClaimSnapshot c) {
        Procedure p = ProcedureCatalog.find(c.procedureCode()).orElse(null);
        double typical = p != null ? p.typicalAmount() : c.billedAmount();
        boolean missingAuth = p != null && requiresPriorAuth(p) && !c.hasPriorAuth();
        boolean mismatch = p != null && !p.isConsistentWith(c.diagnosisCode());
        DayOfWeek dow = c.serviceDate().getDayOfWeek();
        return new double[]{
                Math.log(Math.max(c.billedAmount(), 1) / typical),
                c.inNetwork() ? 0 : 1,
                missingAuth ? 1 : 0,
                Math.log1p(c.daysToSubmit()),
                Math.log1p(c.providerClaims30d()),
                Math.log1p(c.memberClaims90d()),
                dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY ? 1 : 0,
                mismatch ? 1 : 0,
                c.duplicateSuspected() ? 1 : 0
        };
    }
}
