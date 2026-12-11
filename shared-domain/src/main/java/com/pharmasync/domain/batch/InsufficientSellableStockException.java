package com.pharmasync.domain.batch;

public class InsufficientSellableStockException extends RuntimeException {
    private final int requestedQuantity;
    private final int availableQuantity;

    public InsufficientSellableStockException(int requestedQuantity, int availableQuantity) {
        super("Insufficient sellable stock: requested " + requestedQuantity + ", available " + availableQuantity);
        this.requestedQuantity = requestedQuantity;
        this.availableQuantity = availableQuantity;
    }

    public int getRequestedQuantity() {
        return requestedQuantity;
    }

    public int getAvailableQuantity() {
        return availableQuantity;
    }
}
