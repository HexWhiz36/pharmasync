package com.pharmasync.domain.sync;

/**
 * Strategy pattern for deterministic CAP-Availability conflict resolution on sync replay.
 */
public interface ConflictResolutionStrategy {

    ConflictResolutionResult resolve(ConflictContext context);
}
