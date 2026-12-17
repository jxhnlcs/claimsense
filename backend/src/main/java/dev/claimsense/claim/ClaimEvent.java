package dev.claimsense.claim;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

import java.time.Instant;

/** Histórico de auditoria só de inclusão: quem fez o quê com um sinistro, e quando. Obrigatório num setor regulado. */
@Entity
public class ClaimEvent {

    public enum Type { RECEIVED, SCORED, ROUTED, DECISION }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "claim_id", nullable = false)
    private Long claimId;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;
    @Column(nullable = false)
    private String actor;
    @Enumerated(EnumType.STRING)
    @Column(name = "from_status")
    private ClaimStatus fromStatus;
    @Enumerated(EnumType.STRING)
    @Column(name = "to_status")
    private ClaimStatus toStatus;
    private String note;

    protected ClaimEvent() {
    }

    public ClaimEvent(Long claimId, Instant occurredAt, Type type, String actor, ClaimStatus fromStatus,
                      ClaimStatus toStatus, String note) {
        this.claimId = claimId;
        this.occurredAt = occurredAt;
        this.type = type;
        this.actor = actor;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.note = note;
    }

    public Long getId() { return id; }
    public Long getClaimId() { return claimId; }
    public Instant getOccurredAt() { return occurredAt; }
    public Type getType() { return type; }
    public String getActor() { return actor; }
    public ClaimStatus getFromStatus() { return fromStatus; }
    public ClaimStatus getToStatus() { return toStatus; }
    public String getNote() { return note; }
}
