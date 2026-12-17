package dev.claimsense.ml;

import dev.claimsense.reference.ProcedureCatalog;
import dev.claimsense.reference.ProcedureCatalog.Procedure;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Gera sinistros sintéticos rotulados. Dados reais de sinistros são PHI e não podem ir para um repositório
 * de demonstração, então os rótulos vêm de um logit "verdade" escondido mais ruído. O modelo nunca vê essa
 * fórmula: precisa aprendê-la pelos exemplos, e o ruído deixa o problema imperfeito como na vida real.
 */
public final class SyntheticClaimGenerator {

    public record LabelledClaim(ClaimSnapshot claim, boolean needsReview) {
    }

    private final Random random;

    public SyntheticClaimGenerator(long seed) {
        this.random = new Random(seed);
    }

    public List<LabelledClaim> generate(int n) {
        List<LabelledClaim> out = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            ClaimSnapshot c = nextClaim(LocalDate.of(2026, 1, 1).plusDays(random.nextInt(330)));
            out.add(new LabelledClaim(c, random.nextDouble() < groundTruthProbability(c)));
        }
        return out;
    }

    public ClaimSnapshot nextClaim(LocalDate serviceDate) {
        List<Procedure> procs = ProcedureCatalog.all();
        Procedure p = procs.get(random.nextInt(procs.size()));
        double billed = p.typicalAmount() * Math.exp(random.nextGaussian() * 0.25);
        if (random.nextDouble() < 0.12) {
            billed *= 1.8 + random.nextDouble() * 2.2; // upcoding / cobrança inflada
        }
        boolean inNetwork = random.nextDouble() < 0.85;
        boolean hasAuth = !FeatureExtractor.requiresPriorAuth(p) || random.nextDouble() < 0.8;
        String dx = random.nextDouble() < 0.85 ? consistentDiagnosis(p) : pick(ProcedureCatalog.SAMPLE_DIAGNOSES);
        long days = random.nextDouble() < 0.10 ? 60 + random.nextInt(140) : 1 + (long) (-Math.log(1 - random.nextDouble()) * 10);
        int providerVolume = random.nextDouble() < 0.08 ? 120 + random.nextInt(180) : Math.max(1, (int) (20 + random.nextGaussian() * 8));
        int memberClaims = random.nextDouble() < 0.05 ? 15 + random.nextInt(15) : random.nextInt(7);
        boolean duplicate = random.nextDouble() < 0.04;
        return new ClaimSnapshot(p.code(), dx, Math.round(billed * 100) / 100.0, inNetwork, hasAuth, serviceDate,
                days, providerVolume, memberClaims, duplicate);
    }

    /** Verdade escondida, usada só para criar os rótulos. */
    static double groundTruthProbability(ClaimSnapshot c) {
        double[] x = FeatureExtractor.extract(c);
        double logit = -3.4
                + 1.9 * Math.max(0, x[0])        // só cobrar a mais é suspeito
                + 0.7 * x[1]
                + 1.6 * x[2]
                + 0.45 * Math.max(0, x[3] - 3.0)  // envio atrasado (> ~20 dias)
                + 0.9 * Math.max(0, x[4] - 4.0)   // volume do prestador fora do normal
                + 0.6 * Math.max(0, x[5] - 2.0)
                + 0.25 * x[6]
                + 1.5 * x[7]
                + 2.8 * x[8];
        return 1 / (1 + Math.exp(-logit));
    }

    private String consistentDiagnosis(Procedure p) {
        List<String> ok = ProcedureCatalog.SAMPLE_DIAGNOSES.stream().filter(p::isConsistentWith).toList();
        return pick(ok.isEmpty() ? ProcedureCatalog.SAMPLE_DIAGNOSES : ok);
    }

    private String pick(List<String> values) {
        return values.get(random.nextInt(values.size()));
    }

    public Random random() {
        return random;
    }
}
