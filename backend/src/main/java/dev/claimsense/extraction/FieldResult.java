package dev.claimsense.extraction;

import java.util.List;

/** Um campo extraído depois da validação: o valor, quanto confiar nele, e por quê. */
public record FieldResult(String field, String value, Confidence confidence, String evidence, List<String> issues) {

    public enum Confidence {
        /** Valor aparece literalmente numa citação que existe no documento, e o formato é válido. */
        HIGH,
        /** Citação confere, mas o valor foi reescrito (ex.: uma data) ou pede uma checagem leve. */
        MEDIUM,
        /** Ausente, formato inválido, ou citação não encontrada no documento: uma pessoa precisa conferir. */
        LOW
    }
}
