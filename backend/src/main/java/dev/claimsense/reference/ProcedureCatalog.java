package dev.claimsense.reference;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tabela de referência de CPT pequena e ilustrativa. Em produção isso vem de uma tabela de
 * honorários (valores contratados por prestador/região) e de um motor de regras clínicas (ex.: NCCI).
 */
public final class ProcedureCatalog {

    public record Procedure(String code, String description, String category, double typicalAmount,
                            List<String> allowedDiagnosisPrefixes) {

        /** Coerência diagnóstico/procedimento: lista de prefixos vazia significa "qualquer diagnóstico é plausível". */
        public boolean isConsistentWith(String diagnosisCode) {
            if (allowedDiagnosisPrefixes.isEmpty() || diagnosisCode == null) {
                return true;
            }
            String dx = diagnosisCode.toUpperCase();
            return allowedDiagnosisPrefixes.stream().anyMatch(dx::startsWith);
        }
    }

    private static final List<Procedure> ALL = List.of(
            new Procedure("99213", "Consulta, paciente já atendido (baixa/moderada)", "EVALUATION", 130, List.of()),
            new Procedure("99214", "Consulta, paciente já atendido (moderada)", "EVALUATION", 190, List.of()),
            new Procedure("99285", "Atendimento de emergência, alta gravidade", "EVALUATION", 1200, List.of()),
            new Procedure("71046", "Raio-X de tórax, 2 incidências", "IMAGING", 90, List.of("J", "R", "I")),
            new Procedure("73721", "Ressonância de joelho sem contraste", "IMAGING", 1100, List.of("M", "S")),
            new Procedure("93000", "Eletrocardiograma (ECG) completo", "CARDIOLOGY", 60, List.of("I", "R", "Z")),
            new Procedure("80053", "Painel metabólico completo", "LAB", 45, List.of()),
            new Procedure("85025", "Hemograma completo", "LAB", 30, List.of()),
            new Procedure("29881", "Artroscopia de joelho com meniscectomia", "SURGERY", 4500, List.of("M", "S")),
            new Procedure("90837", "Psicoterapia, 60 minutos", "BEHAVIORAL", 180, List.of("F")),
            new Procedure("97110", "Exercício terapêutico, 15 minutos", "THERAPY", 80, List.of("M", "S", "G")));

    private static final Map<String, Procedure> BY_CODE =
            ALL.stream().collect(Collectors.toUnmodifiableMap(Procedure::code, Function.identity()));

    private ProcedureCatalog() {
    }

    public static Optional<Procedure> find(String code) {
        return Optional.ofNullable(code).map(BY_CODE::get);
    }

    public static List<Procedure> all() {
        return ALL;
    }

    /** Códigos de diagnóstico usados pelo gerador de dados sintéticos (a letra é o capítulo do CID-10). */
    public static final List<String> SAMPLE_DIAGNOSES = List.of(
            "J18.9", "M17.11", "S83.241A", "I10", "F41.1", "E11.9", "R07.9", "Z00.00", "G89.29");
}
