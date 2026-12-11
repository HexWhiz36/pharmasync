package com.pharmasync.hq.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record PrescriptionRegisterResponse(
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
}
