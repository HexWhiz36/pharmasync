package com.pharmasync.branch.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record PosCheckoutRequest(
        @NotEmpty @Valid List<PosSaleRequest> items
) {
}
