package com.minimarket.exception;

public class InsufficientStockException extends ConflictException {

    private final String productCode;
    private final int requested;
    private final int available;

    public InsufficientStockException(String productCode, int requested, int available) {
        super("inventory.stock.insufficient", productCode, available, requested);
        this.productCode = productCode;
        this.requested = requested;
        this.available = available;
    }

    public String getProductCode() {
        return productCode;
    }

    public int getRequested() {
        return requested;
    }

    public int getAvailable() {
        return available;
    }
}
