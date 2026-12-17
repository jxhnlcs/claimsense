package dev.claimsense.extraction;

import dev.claimsense.extraction.FieldResult.Confidence;
import dev.claimsense.reference.ProcedureCatalog;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Avalia toda saída da IA antes que alguém dependa dela: checagem de formato (CPT, CID-10, NPI, datas) e
 * checagem de grounding (a citação precisa existir no documento original e conter o valor).
 */
public final class ExtractionValidator {

    public static final List<String> REQUIRED = List.of(
            "memberId", "providerName", "providerNpi", "serviceDate", "procedureCode", "diagnosisCode", "billedAmount");

    private static final Pattern CPT = Pattern.compile("\\d{5}");
    private static final Pattern ICD10 = Pattern.compile("[A-TV-Z][0-9][0-9A-Z](\\.[0-9A-Z]{1,4})?");
    private static final Pattern NPI = Pattern.compile("\\d{10}");
    private static final DateTimeFormatter US = DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US);

    private ExtractionValidator() {
    }

    public static Map<String, FieldResult> validate(ExtractedClaim e, String sourceText, LocalDate today) {
        Map<String, String> quotes = new LinkedHashMap<>();
        if (e.evidence() != null) {
            for (ExtractedClaim.Evidence ev : e.evidence()) {
                if (ev != null && ev.field() != null && ev.quote() != null) quotes.putIfAbsent(ev.field(), ev.quote());
            }
        }
        String amount = e.billedAmount() > 0 ? String.format(Locale.US, "%.2f", e.billedAmount()) : "";
        Map<String, String> values = new LinkedHashMap<>();
        values.put("memberId", nz(e.memberId()));
        values.put("providerName", nz(e.providerName()));
        values.put("providerNpi", nz(e.providerNpi()));
        values.put("serviceDate", nz(e.serviceDate()));
        values.put("procedureCode", nz(e.procedureCode()));
        values.put("diagnosisCode", nz(e.diagnosisCode()).toUpperCase());
        values.put("billedAmount", amount);
        values.put("networkStatus", nz(e.networkStatus()));
        values.put("priorAuthNumber", nz(e.priorAuthNumber()));

        String normalizedSource = normalize(sourceText);
        Map<String, FieldResult> out = new LinkedHashMap<>();
        values.forEach((field, value) -> out.put(field, check(field, value, quotes.get(field), normalizedSource, today)));
        return out;
    }

    private static FieldResult check(String field, String value, String quote, String source, LocalDate today) {
        List<String> issues = new ArrayList<>();
        if (value.isEmpty()) {
            if (REQUIRED.contains(field)) issues.add("Não encontrado no documento");
            return new FieldResult(field, value, REQUIRED.contains(field) ? Confidence.LOW : Confidence.MEDIUM, null, issues);
        }
        formatIssues(field, value, today, issues);

        boolean grounded = quote != null && !quote.isBlank() && source.contains(normalize(quote));
        if (!grounded) issues.add(quote == null ? "Nenhuma citação de evidência devolvida" : "Citação de evidência não encontrada no documento");
        boolean literal = grounded && valueAppearsIn(field, value, normalize(quote));
        if (grounded && !literal) issues.add("O valor não aparece literalmente na citação");

        Confidence confidence;
        if (!grounded || issues.stream().anyMatch(i -> i.startsWith("Inválido"))) confidence = Confidence.LOW;
        else if (!literal || !issues.isEmpty()) confidence = Confidence.MEDIUM;
        else confidence = Confidence.HIGH;
        return new FieldResult(field, value, confidence, quote, issues);
    }

    private static void formatIssues(String field, String value, LocalDate today, List<String> issues) {
        switch (field) {
            case "procedureCode" -> {
                if (!CPT.matcher(value).matches()) issues.add("Inválido: formato de CPT (esperado 5 dígitos)");
                else if (ProcedureCatalog.find(value).isEmpty()) issues.add("CPT fora do catálogo de referência");
            }
            case "diagnosisCode" -> {
                if (!ICD10.matcher(value).matches()) issues.add("Inválido: formato de CID-10 (ICD-10-CM)");
            }
            case "providerNpi" -> {
                if (!NPI.matcher(value).matches()) issues.add("Inválido: NPI (esperado 10 dígitos)");
            }
            case "serviceDate" -> {
                try {
                    if (LocalDate.parse(value).isAfter(today)) issues.add("Inválido: data de atendimento no futuro");
                } catch (DateTimeParseException ex) {
                    issues.add("Inválido: formato de data (esperado AAAA-MM-DD)");
                }
            }
            default -> {
            }
        }
    }

    private static boolean valueAppearsIn(String field, String value, String quote) {
        String v = normalize(value);
        if (quote.contains(v)) return true;
        return switch (field) {
            case "serviceDate" -> {
                try {
                    LocalDate d = LocalDate.parse(value);
                    yield quote.contains(d.format(US)) || quote.contains(d.getMonthValue() + "/" + d.getDayOfMonth() + "/" + d.getYear());
                } catch (DateTimeParseException ex) {
                    yield false;
                }
            }
            case "billedAmount" -> quote.replace(",", "").contains(v);
            case "networkStatus" -> quote.replace(' ', '-').contains(v);
            default -> false;
        };
    }

    static String normalize(String s) {
        return s == null ? "" : s.replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }

    private static String nz(String s) {
        return s == null ? "" : s.trim();
    }
}
