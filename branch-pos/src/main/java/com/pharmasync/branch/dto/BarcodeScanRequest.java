package com.pharmasync.branch.dto;

import jakarta.validation.constraints.NotBlank;

public record BarcodeScanRequest(@NotBlank String rawBarcode) {
}
