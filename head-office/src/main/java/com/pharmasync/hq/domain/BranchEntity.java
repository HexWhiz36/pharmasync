package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "branches")
public class BranchEntity {

    @Id
    @Column(name = "branch_id", length = 64)
    private String branchId;

    @Column(nullable = false, length = 160)
    private String name;

    @Column(name = "region_code", nullable = false, length = 64)
    private String regionCode;

    @Column(name = "last_sync_at")
    private Instant lastSyncAt;

    @Column(name = "last_acked_logical_clock", nullable = false)
    private long lastAckedLogicalClock = 0L;

    @Column(name = "last_sent_delta_clock", nullable = false)
    private long lastSentDeltaClock = 0L;

    protected BranchEntity() {
    }

    public BranchEntity(String branchId, String name, String regionCode) {
        this.branchId = branchId;
        this.name = name;
        this.regionCode = regionCode;
    }

    public String getBranchId() {
        return branchId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getRegionCode() {
        return regionCode;
    }

    public void setRegionCode(String regionCode) {
        this.regionCode = regionCode;
    }

    public Instant getLastSyncAt() {
        return lastSyncAt;
    }

    public void setLastSyncAt(Instant lastSyncAt) {
        this.lastSyncAt = lastSyncAt;
    }

    public long getLastAckedLogicalClock() {
        return lastAckedLogicalClock;
    }

    public void setLastAckedLogicalClock(long lastAckedLogicalClock) {
        this.lastAckedLogicalClock = lastAckedLogicalClock;
    }

    public long getLastSentDeltaClock() {
        return lastSentDeltaClock;
    }

    public void setLastSentDeltaClock(long lastSentDeltaClock) {
        this.lastSentDeltaClock = lastSentDeltaClock;
    }
}
