package com.pharmasync.domain.sync;

import java.time.LocalDate;

public record RxDetails(
        String prescriberRegNo,
        String patientName,
        LocalDate prescriptionDate
) {
    public boolean isComplete() {
        return prescriberRegNo != null && !prescriberRegNo.isBlank()
                && patientName != null && !patientName.isBlank()
                && prescriptionDate != null;
    }
}
