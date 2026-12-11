package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "regional_prices", uniqueConstraints = {
        @UniqueConstraint(name = "uk_medicine_region", columnNames = {"medicine_id", "region_code"})
})
public class RegionalPriceEntity {

    @Id
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "medicine_id", nullable = false)
    private MedicineEntity medicine;

    @Column(name = "region_code", nullable = false, length = 64)
    private String regionCode;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(name = "version_clock", nullable = false)
    private long versionClock;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected RegionalPriceEntity() {
    }

    public RegionalPriceEntity(
            UUID id,
            MedicineEntity medicine,
            String regionCode,
            BigDecimal unitPrice,
            long versionClock,
            Instant updatedAt
    ) {
        this.id = id;
        this.medicine = medicine;
        this.regionCode = regionCode;
        this.unitPrice = unitPrice;
        this.versionClock = versionClock;
        this.updatedAt = updatedAt;
    }

    public UUID getId() {
        return id;
    }

    public MedicineEntity getMedicine() {
        return medicine;
    }

    public String getRegionCode() {
        return regionCode;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public long getVersionClock() {
        return versionClock;
    }

    public void setVersionClock(long versionClock) {
        this.versionClock = versionClock;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
