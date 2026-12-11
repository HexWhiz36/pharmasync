package com.pharmasync.branch.domain;

import com.pharmasync.domain.catalogue.DosageForm;
import com.pharmasync.domain.catalogue.PackHierarchy;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.util.UUID;

@Entity
@Table(name = "local_medicines")
public class LocalMedicineEntity {

    @Id
    private UUID id;

    @Column(nullable = false, unique = true, length = 64)
    private String sku;

    @Column(name = "generic_name", nullable = false, length = 160)
    private String genericName;

    @Column(name = "brand_name", nullable = false, length = 160)
    private String brandName;

    @Column(nullable = false, length = 64)
    private String strength;

    @Enumerated(EnumType.STRING)
    @Column(name = "dosage_form", nullable = false, length = 32)
    private DosageForm dosageForm;

    @Column(name = "units_per_strip", nullable = false)
    private int unitsPerStrip;

    @Column(name = "strips_per_box", nullable = false)
    private int stripsPerBox;

    @Column(name = "prescription_only", nullable = false)
    private boolean prescriptionOnly;

    @Column(name = "unit_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal unitPrice;

    @Column(nullable = false)
    private boolean active = true;

    protected LocalMedicineEntity() {
    }

    public LocalMedicineEntity(
            UUID id,
            String sku,
            String genericName,
            String brandName,
            String strength,
            DosageForm dosageForm,
            int unitsPerStrip,
            int stripsPerBox,
            boolean prescriptionOnly,
            BigDecimal unitPrice,
            boolean active
    ) {
        this.id = id;
        this.sku = sku;
        this.genericName = genericName;
        this.brandName = brandName;
        this.strength = strength;
        this.dosageForm = dosageForm;
        this.unitsPerStrip = unitsPerStrip;
        this.stripsPerBox = stripsPerBox;
        this.prescriptionOnly = prescriptionOnly;
        this.unitPrice = unitPrice;
        this.active = active;
    }

    public PackHierarchy toPackHierarchy() {
        return PackHierarchy.of(unitsPerStrip, stripsPerBox);
    }

    public UUID getId() {
        return id;
    }

    public String getSku() {
        return sku;
    }

    public void setSku(String sku) {
        this.sku = sku;
    }

    public String getGenericName() {
        return genericName;
    }

    public void setGenericName(String genericName) {
        this.genericName = genericName;
    }

    public String getBrandName() {
        return brandName;
    }

    public void setBrandName(String brandName) {
        this.brandName = brandName;
    }

    public String getStrength() {
        return strength;
    }

    public void setStrength(String strength) {
        this.strength = strength;
    }

    public DosageForm getDosageForm() {
        return dosageForm;
    }

    public void setDosageForm(DosageForm dosageForm) {
        this.dosageForm = dosageForm;
    }

    public int getUnitsPerStrip() {
        return unitsPerStrip;
    }

    public void setUnitsPerStrip(int unitsPerStrip) {
        this.unitsPerStrip = unitsPerStrip;
    }

    public int getStripsPerBox() {
        return stripsPerBox;
    }

    public void setStripsPerBox(int stripsPerBox) {
        this.stripsPerBox = stripsPerBox;
    }

    public boolean isPrescriptionOnly() {
        return prescriptionOnly;
    }

    public void setPrescriptionOnly(boolean prescriptionOnly) {
        this.prescriptionOnly = prescriptionOnly;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
