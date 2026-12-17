package dev.claimsense.config;

import dev.claimsense.claim.Claim;
import dev.claimsense.claim.ClaimRepository;
import dev.claimsense.claim.ClaimService;
import dev.claimsense.claim.NewClaim;
import dev.claimsense.ml.ClaimSnapshot;
import dev.claimsense.ml.SyntheticClaimGenerator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Random;

/** Preenche um banco vazio com sinistros sintéticos para a fila ter o que mostrar. */
@Component
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final List<String[]> PROVIDERS = List.of(
            new String[]{"1457382910", "Bayside Family Medicine"},
            new String[]{"1093847561", "St. Augustine Imaging Center"},
            new String[]{"1678293045", "Harbor Orthopedic Associates"},
            new String[]{"1928374650", "Mercy General Hospital"},
            new String[]{"1384756029", "Sunrise Behavioral Health"},
            new String[]{"1205938476", "ClearPath Laboratories"},
            new String[]{"1772039485", "Gulf Coast Physical Therapy"});

    private final ClaimRepository claims;
    private final ClaimService service;
    private final Clock clock;
    private final boolean enabled;
    private final int count;

    public DemoDataSeeder(ClaimRepository claims, ClaimService service, Clock clock,
                          @Value("${claimsense.seed.enabled}") boolean enabled,
                          @Value("${claimsense.seed.claims}") int count) {
        this.claims = claims;
        this.service = service;
        this.clock = clock;
        this.enabled = enabled;
        this.count = count;
    }

    /** Cirurgia ou ressonância cobrada a mais, fora da rede, sem autorização prévia e com diagnóstico que não combina. */
    private static ClaimSnapshot suspicious(ClaimSnapshot s, Random random) {
        String cpt = random.nextBoolean() ? "29881" : "73721";
        double typical = cpt.equals("29881") ? 4500 : 1100;
        return new ClaimSnapshot(cpt, "F41.1", Math.round(typical * (2.5 + random.nextDouble() * 1.5) * 100) / 100.0,
                false, false, s.serviceDate(), 45 + random.nextInt(60), s.providerClaims30d(), s.memberClaims90d(), false);
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!enabled || claims.count() > 0) return;
        SyntheticClaimGenerator generator = new SyntheticClaimGenerator(7);
        Random random = generator.random();
        LocalDate today = LocalDate.now(clock);
        for (int i = 0; i < count; i++) {
            ClaimSnapshot s = generator.nextClaim(today.minusDays(5 + random.nextInt(60)));
            if (i % 8 == 3) s = suspicious(s, random); // alguns casos claramente suspeitos, para todas as rotas aparecerem
            String[] provider = PROVIDERS.get(random.nextInt(PROVIDERS.size()));
            long days = Math.min(s.daysToSubmit(), java.time.temporal.ChronoUnit.DAYS.between(s.serviceDate(), today));
            NewClaim claim = new NewClaim("NWH" + (100_000_000 + random.nextInt(900_000_000)), provider[0], provider[1],
                    s.serviceDate(), s.procedureCode(), s.diagnosisCode(), BigDecimal.valueOf(s.billedAmount()),
                    s.inNetwork(), s.hasPriorAuth() ? "PA-" + (10_000 + random.nextInt(90_000)) : null);
            service.submit(claim, Claim.Source.SEED, s.serviceDate().plusDays(days).atStartOfDay(ZoneOffset.UTC).toInstant());
        }
        log.info("{} sinistros sintéticos criados", count);
    }
}
