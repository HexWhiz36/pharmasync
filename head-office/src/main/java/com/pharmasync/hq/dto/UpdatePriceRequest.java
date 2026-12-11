package com.pharmasync.hq.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record UpdatePriceRequest(
        @NotBlank String regionCode,
        @NotNull @DecimalMin("0.01") BigDecimal unitPrice
) {
}
