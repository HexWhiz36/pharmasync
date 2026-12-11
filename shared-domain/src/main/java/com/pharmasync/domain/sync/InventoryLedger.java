package com.pharmasync.domain.sync;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Receiver abstraction for executing/replaying OperationCommand instances.
 */
public interface InventoryLedger {

    void recordSale(UUID opId, UUID batchId, int quantitySold, BigDecimal unitPrice, Instant occurredAt, RxDetails rxDetails);

    void recordReturn(UUID opId, UUID batchId, int quantityReturned, BigDecimal unitPrice, Instant occurredAt);

    void recordReceive(UUID opId, UUID batchId, int quantityReceived, BigDecimal unitPrice, Instant occurredAt);

    void recordStockCount(UUID opId, UUID batchId, int qtyDelta, Instant occurredAt);

    void recordTransferDispatch(UUID opId, UUID batchId, int quantityDispatched, Instant occurredAt);

    void recordTransferReceive(UUID opId, UUID batchId, int quantityReceived, Instant occurredAt);
}
