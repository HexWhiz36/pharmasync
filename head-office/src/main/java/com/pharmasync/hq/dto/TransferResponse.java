package com.pharmasync.hq.dto;

import com.pharmasync.hq.domain.TransferStatus;

import java.time.Instant;
import java.util.UUID;

public record TransferResponse(
        UUID id,
        String sourceBranchId,
        String targetBranchId,
        UUID batchId,
        UUID medicineId,
        int dispatchedQty,
        Integer receivedQty,
        int discrepancyQty,
        boolean discrepancyFlagged,
        TransferStatus status,
        Instant dispatchedAt,
        Instant receivedAt
) {
}
