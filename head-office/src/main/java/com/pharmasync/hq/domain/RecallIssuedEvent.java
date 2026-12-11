package com.pharmasync.hq.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Observer pattern domain event emitted when HQ issues a batch recall.
 */
public record RecallIssuedEvent(
        UUID recallId,
        UUID batchId,
        UUID medicineId,
        String batchNumber,
        Instant recalledAt,
        String reason,
        long versionClock
) {
}
