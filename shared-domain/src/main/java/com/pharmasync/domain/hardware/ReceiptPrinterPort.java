package com.pharmasync.domain.hardware;

/**
 * Adapter pattern target port for thermal/POS receipt printer integration.
 */
public interface ReceiptPrinterPort {

    String printReceipt(ReceiptDocument document);
}
