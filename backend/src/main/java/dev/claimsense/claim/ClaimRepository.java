package dev.claimsense.claim;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.List;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    // Busca os fatores de risco na mesma query: a fila mostra o fator principal de cada sinistro (evita N+1 e erro de lazy loading).
    @EntityGraph(attributePaths = "riskFactors")
    @Query("select c from Claim c where (:status is null or c.status = :status) order by c.riskScore desc nulls last, c.id desc")
    List<Claim> findQueue(ClaimStatus status);

    long countByProviderNpiAndServiceDateBetween(String providerNpi, LocalDate from, LocalDate to);

    long countByMemberIdAndServiceDateBetween(String memberId, LocalDate from, LocalDate to);

    boolean existsByMemberIdAndProcedureCodeAndServiceDate(String memberId, String procedureCode, LocalDate serviceDate);
}
