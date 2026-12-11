package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "recall_audit_entries")
public class RecallAuditEntryEntity {

    @Id
    private UUID id;

    @Column(name = "recall_id", nullable = false)
    private UUID recallId;

    @Column(name = "op_id", nullable = false, unique = true)
    private UUID opId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "qty_sold", nullable = false)
    private int qtySold;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "recalled_at", nullable = false)
    private Instant recalledAt;

    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected RecallAuditEntryEntity() {
    }

    public RecallAuditEntryEntity(
            UUID id,
            UUID recallId,
            UUID opId,
            String branchId,
            UUID batchId,
            int qtySold,
            Instant occurredAt,
            Instant recalledAt,
            Instant recordedAt
    ) {
        this.id = id;
        this.recallId = recallId;
        this.opId = opId;
        this.branchId = branchId;
        this.batchId = batchId;
        this.qtySold = qtySold;
        this.occurredAt = occurredAt;
        this.recalledAt = recalledAt;
        this.recordedAt = recordedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getRecallId() {
        return recallId;
    }

    public UUID getOpId() {
        return opId;
    }

    public String getBranchId() {
        return branchId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public int getQtySold() {
        return qtySold;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getRecalledAt() {
        return recalledAt;
    }

    public Instant getRecordedAt() {
        return recordedAt;
    }
}
