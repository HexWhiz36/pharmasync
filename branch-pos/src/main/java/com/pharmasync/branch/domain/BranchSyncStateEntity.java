package com.pharmasync.branch.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "branch_sync_state")
public class BranchSyncStateEntity {

    public static final String SINGLETON_ID = "SYNC_STATE";

    @Id
    @Column(length = 32)
    private String id = SINGLETON_ID;

    @Column(name = "next_logical_clock", nullable = false)
    private long nextLogicalClock = 0L;

    @Column(name = "last_acked_logical_clock", nullable = false)
    private long lastAckedLogicalClock = 0L;

    @Column(name = "last_hq_delta_clock", nullable = false)
    private long lastHqDeltaClock = 0L;

    @Column(name = "last_sync_success_at")
    private Instant lastSyncSuccessAt;

    @Column(name = "last_sync_attempt_at")
    private Instant lastSyncAttemptAt;

    @Column(name = "last_sync_error", length = 500)
    private String lastSyncError;

    public BranchSyncStateEntity() {
    }

    public long incrementAndGetLogicalClock() {
        this.nextLogicalClock += 1;
        return this.nextLogicalClock;
    }

    public String getId() {
        return id;
    }

    public long getNextLogicalClock() {
        return nextLogicalClock;
    }

    public long getLastAckedLogicalClock() {
        return lastAckedLogicalClock;
    }

    public void setLastAckedLogicalClock(long lastAckedLogicalClock) {
        this.lastAckedLogicalClock = lastAckedLogicalClock;
    }

    public long getLastHqDeltaClock() {
        return lastHqDeltaClock;
    }

    public void setLastHqDeltaClock(long lastHqDeltaClock) {
        this.lastHqDeltaClock = lastHqDeltaClock;
    }

    public Instant getLastSyncSuccessAt() {
        return lastSyncSuccessAt;
    }

    public void setLastSyncSuccessAt(Instant lastSyncSuccessAt) {
        this.lastSyncSuccessAt = lastSyncSuccessAt;
    }

    public Instant getLastSyncAttemptAt() {
        return lastSyncAttemptAt;
    }

    public void setLastSyncAttemptAt(Instant lastSyncAttemptAt) {
        this.lastSyncAttemptAt = lastSyncAttemptAt;
    }

    public String getLastSyncError() {
        return lastSyncError;
    }

    public void setLastSyncError(String lastSyncError) {
        this.lastSyncError = lastSyncError;
    }
}
