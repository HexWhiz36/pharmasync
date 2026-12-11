package com.pharmasync.domain.sync;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable Command implementation recorded in the branch Outbox / Operation Log
 * and replayed idempotently at Head Office.
 */
public record BranchOperation(
        UUID opId,
        long logicalClock,
        OperationType type,
        UUID batchId,
        int qtyDelta,
        BigDecimal unitPrice,
        Instant occurredAt,
        RxDetails rxDetails
) implements OperationCommand {

    public BranchOperation {
        Objects.requireNonNull(opId, "opId must not be null");
        if (logicalClock <= 0) {
            throw new IllegalArgumentException("logicalClock must be positive: " + logicalClock);
        }
        Objects.requireNonNull(type, "type must not be null");
        Objects.requireNonNull(batchId, "batchId must not be null");
        Objects.requireNonNull(unitPrice, "unitPrice must not be null");
        if (unitPrice.signum() < 0) {
            throw new IllegalArgumentException("unitPrice must be non-negative: " + unitPrice);
        }
        Objects.requireNonNull(occurredAt, "occurredAt must not be null");

        switch (type) {
            case SALE, TRANSFER_DISPATCH -> {
                if (qtyDelta >= 0) {
                    throw new IllegalArgumentException(type + " requires negative qtyDelta, got: " + qtyDelta);
                }
            }
            case RETURN, RECEIVE, TRANSFER_RECEIVE -> {
                if (qtyDelta <= 0) {
                    throw new IllegalArgumentException(type + " requires positive qtyDelta, got: " + qtyDelta);
                }
            }
            case STOCK_COUNT -> {
                // Can be positive, negative, or zero adjustment
            }
        }
    }

    @Override
    public void execute(InventoryLedger ledger) {
        Objects.requireNonNull(ledger, "ledger must not be null");
        switch (type) {
            case SALE -> ledger.recordSale(opId, batchId, Math.abs(qtyDelta), unitPrice, occurredAt, rxDetails);
            case RETURN -> ledger.recordReturn(opId, batchId, qtyDelta, unitPrice, occurredAt);
            case RECEIVE -> ledger.recordReceive(opId, batchId, qtyDelta, unitPrice, occurredAt);
            case STOCK_COUNT -> ledger.recordStockCount(opId, batchId, qtyDelta, occurredAt);
            case TRANSFER_DISPATCH -> ledger.recordTransferDispatch(opId, batchId, Math.abs(qtyDelta), occurredAt);
            case TRANSFER_RECEIVE -> ledger.recordTransferReceive(opId, batchId, qtyDelta, occurredAt);
        }
    }
}
