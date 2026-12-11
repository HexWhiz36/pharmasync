package com.pharmasync.hq.domain;

import com.pharmasync.domain.sync.OperationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_branch_operations")
public class ProcessedBranchOperationEntity implements Persistable<UUID> {

    @Id
    @Column(name = "op_id")
    private UUID opId;

    @Transient
    private boolean isNew = true;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "logical_clock", nullable = false)
    private long logicalClock;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 32)
    private OperationType operationType;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "qty_delta", nullable = false)
    private int qtyDelta;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    @Column(name = "conflict_summaries", length = 1000)
    private String conflictSummaries;

    protected ProcessedBranchOperationEntity() {
    }

    public ProcessedBranchOperationEntity(
            UUID opId,
            String branchId,
            long logicalClock,
            OperationType operationType,
            UUID medicineId,
            UUID batchId,
            int qtyDelta,
            BigDecimal unitPrice,
            Instant occurredAt,
            Instant processedAt,
            String conflictSummaries
    ) {
        this.opId = opId;
        this.branchId = branchId;
        this.logicalClock = logicalClock;
        this.operationType = operationType;
        this.medicineId = medicineId;
        this.batchId = batchId;
        this.qtyDelta = qtyDelta;
        this.unitPrice = unitPrice;
        this.occurredAt = occurredAt;
        this.processedAt = processedAt;
        this.conflictSummaries = conflictSummaries;
    }

    @Override
    public UUID getId() {
        return opId;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        this.isNew = false;
    }

    public UUID getOpId() {
        return opId;
    }

    public String getBranchId() {
        return branchId;
    }

    public long getLogicalClock() {
        return logicalClock;
    }

    public OperationType getOperationType() {
        return operationType;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public int getQtyDelta() {
        return qtyDelta;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public Instant getOccurredAt() {
        return occurredAt;
    }

    public Instant getProcessedAt() {
        return processedAt;
    }

    public String getConflictSummaries() {
        return conflictSummaries;
    }
}
