package dev.claimsense.extraction;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Desidentifica PHI (dado de saúde identificável) antes de o texto sair do serviço (ex.: para a API de um LLM).
 * O que precisamos de volta depois (ID do beneficiário) vira um token reversível guardado só em memória; o que
 * nunca precisamos (SSN, nomes, data de nascimento, contatos) é descartado. É o "mínimo necessário" da HIPAA.
 */
public final class PhiRedactor {

    public record Redaction(String text, Map<String, String> tokens, int removedCount) {

        public String restore(String value) {
            if (value == null) return null;
            String out = value;
            for (Map.Entry<String, String> e : tokens.entrySet()) out = out.replace(e.getKey(), e.getValue());
            return out;
        }
    }

    private static final Pattern MEMBER_ID = Pattern.compile("(?i)(member\\s*(?:[il1]d|#|number)\\s*[:#]?\\s*)([A-Z0-9][A-Z0-9-]{5,})");
    private static final Pattern PATIENT = Pattern.compile("(?im)^(\\s*(?:pat[il1]ent|subscriber|insured)(?:'s)?(?: name)?\\s*:\\s*)(.+)$");
    private static final Pattern ADDRESS = Pattern.compile("(?im)^(\\s*(?:patient )?address\\s*:\\s*)(.+)$");
    private static final Pattern DOB = Pattern.compile("(?i)((?:DOB|date of birth)\\s*:\\s*)(\\S+)");
    private static final Pattern SSN = Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.]+");
    private static final Pattern PHONE = Pattern.compile("\\(?\\b\\d{3}\\)?[-. ]\\d{3}[-. ]\\d{4}\\b");

    public Redaction redact(String input) {
        Map<String, String> tokens = new LinkedHashMap<>();
        int[] removed = {0};
        String text = input;

        Matcher m = MEMBER_ID.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String token = "[MEMBER_ID_" + (tokens.size() + 1) + "]";
            tokens.put(token, m.group(2));
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + token));
        }
        m.appendTail(sb);
        text = sb.toString();

        text = replaceGroup(text, PATIENT, "[PATIENT_NAME]", removed);
        text = replaceGroup(text, ADDRESS, "[ADDRESS]", removed);
        text = replaceGroup(text, DOB, "[DOB]", removed);
        text = replaceAll(text, SSN, "[SSN]", removed);
        text = replaceAll(text, EMAIL, "[EMAIL]", removed);
        text = replaceAll(text, PHONE, "[PHONE]", removed);
        return new Redaction(text, Map.copyOf(tokens), removed[0] + tokens.size());
    }

    private static String replaceGroup(String text, Pattern p, String token, int[] counter) {
        Matcher m = p.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            counter[0]++;
            m.appendReplacement(sb, Matcher.quoteReplacement(m.group(1) + token));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    private static String replaceAll(String text, Pattern p, String token, int[] counter) {
        Matcher m = p.matcher(text);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            counter[0]++;
            m.appendReplacement(sb, Matcher.quoteReplacement(token));
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
