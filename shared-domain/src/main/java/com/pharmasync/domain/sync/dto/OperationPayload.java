package com.pharmasync.domain.sync.dto;

import com.pharmasync.domain.sync.BranchOperation;
import com.pharmasync.domain.sync.OperationType;
import com.pharmasync.domain.sync.RxDetails;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record OperationPayload(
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
    public BranchOperation toCommand() {
        return new BranchOperation(opId, logicalClock, type, batchId, qtyDelta, unitPrice, occurredAt, rxDetails);
    }
}
