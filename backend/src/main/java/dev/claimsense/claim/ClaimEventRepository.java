package dev.claimsense.claim;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClaimEventRepository extends JpaRepository<ClaimEvent, Long> {
    List<ClaimEvent> findByClaimIdOrderByOccurredAtAscIdAsc(Long claimId);
}
