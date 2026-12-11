package com.pharmasync.domain.sync;

import com.pharmasync.domain.batch.BatchState;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

public record ConflictContext(
        BranchOperation operation,
        BigDecimal currentCentralPrice,
        int resultingQuantityOnHand,
        BatchState currentBatchState,
        Instant batchRecalledAt
) {
    public ConflictContext {
        Objects.requireNonNull(operation, "operation must not be null");
        Objects.requireNonNull(currentBatchState, "currentBatchState must not be null");
    }
}
