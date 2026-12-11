package com.pharmasync.domain.hardware;

/**
 * Adapter pattern target port for barcode scanner integration.
 */
public interface BarcodeScannerPort {

    ScannedBarcode scan(String rawBarcodeInput);
}
