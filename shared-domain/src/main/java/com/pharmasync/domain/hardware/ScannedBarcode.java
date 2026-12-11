package com.pharmasync.domain.hardware;

public record ScannedBarcode(
        String rawCode,
        String sku,
        String batchNumber
) {
}
