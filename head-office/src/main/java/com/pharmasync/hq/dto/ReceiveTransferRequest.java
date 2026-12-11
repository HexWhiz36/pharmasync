package com.pharmasync.hq.dto;

import jakarta.validation.constraints.Min;

public record ReceiveTransferRequest(
        @Min(0) int receivedQty
) {
}
