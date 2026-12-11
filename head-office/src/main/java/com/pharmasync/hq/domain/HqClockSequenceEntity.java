package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "hq_clock_sequence")
public class HqClockSequenceEntity {

    @Id
    @Column(name = "seq_name", length = 64)
    private String seqName;

    @Column(name = "current_value", nullable = false)
    private long currentValue;

    protected HqClockSequenceEntity() {
    }

    public HqClockSequenceEntity(String seqName, long currentValue) {
        this.seqName = seqName;
        this.currentValue = currentValue;
    }

    public String getSeqName() {
        return seqName;
    }

    public long getCurrentValue() {
        return currentValue;
    }

    public long incrementAndGet() {
        this.currentValue += 1;
        return this.currentValue;
    }
}
