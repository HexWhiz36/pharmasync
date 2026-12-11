package com.pharmasync.branch.infrastructure.adapter;

import com.pharmasync.domain.hardware.BarcodeScannerPort;
import com.pharmasync.domain.hardware.ScannedBarcode;
import org.springframework.stereotype.Component;

/**
 * Adapter pattern implementation adapting raw POS barcode input into ScannedBarcode.
 * Supports "SKU|BATCH_NUMBER" or plain "SKU" format.
 */
@Component
public class MockBarcodeScannerAdapter implements BarcodeScannerPort {

    @Override
    public ScannedBarcode scan(String rawBarcodeInput) {
        if (rawBarcodeInput == null || rawBarcodeInput.isBlank()) {
            throw new IllegalArgumentException("Barcode input must not be blank");
        }
        String trimmed = rawBarcodeInput.trim();
        int sep = trimmed.indexOf('|');
        if (sep > 0 && sep < trimmed.length() - 1) {
            return new ScannedBarcode(
                    trimmed,
                    trimmed.substring(0, sep).trim(),
                    trimmed.substring(sep + 1).trim()
            );
        }
        return new ScannedBarcode(trimmed, trimmed, null);
    }
}
