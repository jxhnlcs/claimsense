package dev.claimsense.claim;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ClaimStatusTest {

    @Test
    void finalStatesAreTerminal() {
        assertThat(ClaimStatus.APPROVED.allowedNext()).isEmpty();
        assertThat(ClaimStatus.DENIED.allowedNext()).isEmpty();
        assertThat(ClaimStatus.AUTO_APPROVED.allowedNext()).isEmpty();
    }

    @Test
    void reviewCanRequestMoreInformationAndComeBack() {
        assertThat(ClaimStatus.IN_REVIEW.canMoveTo(ClaimStatus.PENDING_INFO)).isTrue();
        assertThat(ClaimStatus.PENDING_INFO.canMoveTo(ClaimStatus.IN_REVIEW)).isTrue();
        assertThat(ClaimStatus.RECEIVED.canMoveTo(ClaimStatus.APPROVED)).isFalse();
    }
}
