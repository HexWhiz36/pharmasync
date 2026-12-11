package com.pharmasync.domain.sync;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Command pattern interface representing an immutable, replayable stock mutation operation.
 */
public interface OperationCommand {

    UUID opId();

    long logicalClock();

    OperationType type();

    UUID batchId();

    int qtyDelta();

    BigDecimal unitPrice();

    Instant occurredAt();

    RxDetails rxDetails();

    void execute(InventoryLedger ledger);
}
