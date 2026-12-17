package dev.claimsense.extraction;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Extrator determinístico, baseado nos rótulos do formulário. É o fallback offline e a linha de base que o
 * extrator com LLM precisa superar no golden set: funciona em formulários limpos e quebra em texto livre
 * ou layouts diferentes.
 */
public class RegexDocumentExtractor implements DocumentExtractor {

    private static final Pattern MEMBER = Pattern.compile("(?i)member\\s*(?:id|#|number)\\s*[:#]?\\s*(\\S+)");
    private static final Pattern PROVIDER = Pattern.compile("(?im)^\\s*(?:rendering |billing )?provider(?: name)?\\s*:\\s*(.+?)\\s*$");
    private static final Pattern NPI = Pattern.compile("(?i)NPI\\s*[:#]?\\s*(\\d{10})");
    private static final Pattern DATE = Pattern.compile("(?i)(?:date of service|service date|DOS)\\s*:?\\s*(\\d{1,2}/\\d{1,2}/\\d{4}|\\d{4}-\\d{2}-\\d{2})");
    private static final Pattern CPT = Pattern.compile("(?i)(?:CPT|procedure(?: code)?)\\s*(?:code)?\\s*[:#]?\\s*(\\d{5})\\b");
    private static final Pattern ICD = Pattern.compile("(?i)(?:ICD-10(?:-CM)?|diagnosis(?: code)?|dx)\\s*(?:code)?\\s*[:#]?\\s*([A-TV-Z]\\d[0-9A-Z](?:\\.[0-9A-Z]{1,4})?)\\b");
    private static final Pattern AMOUNT = Pattern.compile("(?i)(?:total charges?|billed amount|amount billed|total billed)\\s*:?\\s*\\$?\\s*([\\d,]+\\.\\d{2})");
    private static final Pattern NETWORK = Pattern.compile("(?i)\\b(in[- ]network|out[- ]of[- ]network)\\b");
    private static final Pattern AUTH = Pattern.compile("(?i)prior auth(?:orization)?\\s*(?:#|number|no\\.?)?\\s*:?\\s*([A-Z0-9][A-Z0-9-]{4,})");
    private static final DateTimeFormatter US = DateTimeFormatter.ofPattern("M/d/yyyy");

    @Override
    public String name() {
        return "regex-baseline";
    }

    @Override
    public ExtractedClaim extract(String text) {
        List<ExtractedClaim.Evidence> evidence = new ArrayList<>();
        String member = find(text, MEMBER, "memberId", evidence);
        String provider = find(text, PROVIDER, "providerName", evidence);
        String npi = find(text, NPI, "providerNpi", evidence);
        String date = find(text, DATE, "serviceDate", evidence);
        String cpt = find(text, CPT, "procedureCode", evidence);
        String icd = find(text, ICD, "diagnosisCode", evidence);
        String amount = find(text, AMOUNT, "billedAmount", evidence);
        String network = find(text, NETWORK, "networkStatus", evidence);
        String auth = find(text, AUTH, "priorAuthNumber", evidence);
        return new ExtractedClaim(member, provider, npi, toIso(date), cpt, icd.toUpperCase(),
                amount.isEmpty() ? 0 : Double.parseDouble(amount.replace(",", "")),
                network.isEmpty() ? "" : network.toLowerCase().replace(' ', '-'), auth, evidence);
    }

    private static String find(String text, Pattern p, String field, List<ExtractedClaim.Evidence> evidence) {
        Matcher m = p.matcher(text);
        if (!m.find()) return "";
        evidence.add(new ExtractedClaim.Evidence(field, m.group().trim()));
        return m.group(1).trim();
    }

    private static String toIso(String date) {
        if (date.isEmpty() || date.contains("-")) return date;
        return LocalDate.parse(date, US).toString();
    }
}
