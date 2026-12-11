package com.pharmasync.branch.domain;

import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.domain.sync.RxDetails;
import com.pharmasync.domain.sync.dto.OperationPayload;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Append-only Outbox / Operation Log table persisted in the same @Transactional boundary
 * as local stock mutations (Repository & Unit of Work pattern).
 */
@Entity
@Table(name = "outbox_operations", indexes = {
        @Index(name = "idx_outbox_synced_clock", columnList = "synced, logical_clock")
})
public class OutboxOperationEntity {

    @Id
    @Column(name = "op_id")
    private UUID opId;

    @Column(name = "logical_clock", nullable = false, unique = true)
    private long logicalClock;

    @Enumerated(EnumType.STRING)
    @Column(name = "operation_type", nullable = false, length = 32)
    private OperationType type;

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

    @Column(name = "prescriber_reg_no", length = 120)
    private String prescriberRegNo;

    @Column(name = "patient_name", length = 160)
    private String patientName;

    @Column(name = "prescription_date")
    private LocalDate prescriptionDate;

    @Column(nullable = false)
    private boolean synced = false;

    @Column(name = "synced_at")
    private Instant syncedAt;

    @Column(name = "sync_attempts", nullable = false)
    private int syncAttempts = 0;

    @Column(name = "last_error", length = 500)
    private String lastError;

    protected OutboxOperationEntity() {
    }

    public OutboxOperationEntity(
            UUID opId,
            long logicalClock,
            OperationType type,
            UUID medicineId,
            UUID batchId,
            int qtyDelta,
            BigDecimal unitPrice,
            Instant occurredAt,
            RxDetails rxDetails
    ) {
        this.opId = opId;
        this.logicalClock = logicalClock;
        this.type = type;
        this.medicineId = medicineId;
        this.batchId = batchId;
        this.qtyDelta = qtyDelta;
        this.unitPrice = unitPrice;
        this.occurredAt = occurredAt;
        if (rxDetails != null) {
            this.prescriberRegNo = rxDetails.prescriberRegNo();
            this.patientName = rxDetails.patientName();
            this.prescriptionDate = rxDetails.prescriptionDate();
        }
    }

    public OperationPayload toPayload() {
        RxDetails rx = (prescriberRegNo != null || patientName != null || prescriptionDate != null)
                ? new RxDetails(prescriberRegNo, patientName, prescriptionDate)
                : null;
        return new OperationPayload(opId, logicalClock, type, medicineId, batchId, qtyDelta, unitPrice, occurredAt, rx);
    }

    public UUID getOpId() {
        return opId;
    }

    public long getLogicalClock() {
        return logicalClock;
    }

    public OperationType getType() {
        return type;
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

    public String getPrescriberRegNo() {
        return prescriberRegNo;
    }

    public String getPatientName() {
        return patientName;
    }

    public LocalDate getPrescriptionDate() {
        return prescriptionDate;
    }

    public boolean isSynced() {
        return synced;
    }

    public void setSynced(boolean synced) {
        this.synced = synced;
    }

    public Instant getSyncedAt() {
        return syncedAt;
    }

    public void setSyncedAt(Instant syncedAt) {
        this.syncedAt = syncedAt;
    }

    public int getSyncAttempts() {
        return syncAttempts;
    }

    public void setSyncAttempts(int syncAttempts) {
        this.syncAttempts = syncAttempts;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
    }
}
