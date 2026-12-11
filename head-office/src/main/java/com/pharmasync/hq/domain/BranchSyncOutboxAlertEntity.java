package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "branch_sync_outbox_alerts")
public class BranchSyncOutboxAlertEntity {

    @Id
    private UUID id;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "target_branch_id", nullable = false, length = 64)
    private String targetBranchId;

    @Column(name = "reference_id", nullable = false)
    private UUID referenceId;

    @Column(name = "payload_summary", nullable = false, length = 500)
    private String payloadSummary;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected BranchSyncOutboxAlertEntity() {
    }

    public BranchSyncOutboxAlertEntity(
            UUID id,
            String eventType,
            String targetBranchId,
            UUID referenceId,
            String payloadSummary,
            Instant createdAt
    ) {
        this.id = id;
        this.eventType = eventType;
        this.targetBranchId = targetBranchId;
        this.referenceId = referenceId;
        this.payloadSummary = payloadSummary;
        this.createdAt = createdAt;
    }

    public UUID getId() {
        return id;
    }

    public String getEventType() {
        return eventType;
    }

    public String getTargetBranchId() {
        return targetBranchId;
    }

    public UUID getReferenceId() {
        return referenceId;
    }

    public String getPayloadSummary() {
        return payloadSummary;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
