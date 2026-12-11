package com.pharmasync.hq.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "prescription_register")
public class PrescriptionRegisterEntity {

    @Id
    private UUID id;

    @Column(name = "op_id", nullable = false, unique = true)
    private UUID opId;

    @Column(name = "branch_id", nullable = false, length = 64)
    private String branchId;

    @Column(name = "medicine_id", nullable = false)
    private UUID medicineId;

    @Column(name = "batch_id", nullable = false)
    private UUID batchId;

    @Column(name = "quantity_dispensed", nullable = false)
    private int quantityDispensed;

    @Column(name = "prescriber_reg_no", nullable = false, length = 120)
    private String prescriberRegNo;

    @Column(name = "patient_name", nullable = false, length = 160)
    private String patientName;

    @Column(name = "prescription_date", nullable = false)
    private LocalDate prescriptionDate;

    @Column(name = "dispensed_at", nullable = false)
    private Instant dispensedAt;

    protected PrescriptionRegisterEntity() {
    }

    public PrescriptionRegisterEntity(
            UUID id,
            UUID opId,
            String branchId,
            UUID medicineId,
            UUID batchId,
            int quantityDispensed,
            String prescriberRegNo,
            String patientName,
            LocalDate prescriptionDate,
            Instant dispensedAt
    ) {
        this.id = id;
        this.opId = opId;
        this.branchId = branchId;
        this.medicineId = medicineId;
        this.batchId = batchId;
        this.quantityDispensed = quantityDispensed;
        this.prescriberRegNo = prescriberRegNo;
        this.patientName = patientName;
        this.prescriptionDate = prescriptionDate;
        this.dispensedAt = dispensedAt;
    }

    public UUID getId() {
        return id;
    }

    public UUID getOpId() {
        return opId;
    }

    public String getBranchId() {
        return branchId;
    }

    public UUID getMedicineId() {
        return medicineId;
    }

    public UUID getBatchId() {
        return batchId;
    }

    public int getQuantityDispensed() {
        return quantityDispensed;
    }

    public String getPrescriberRegNo() {
        return prescriberRegNo;
    }

    public String getPatientName() {
        return patientName;
    }

    public LocalDate getPrescriptionDate() {
        return prescriptionDate;
    }

    public Instant getDispensedAt() {
        return dispensedAt;
    }
}
