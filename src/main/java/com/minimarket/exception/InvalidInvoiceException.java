package com.minimarket.exception;

public class InvalidInvoiceException extends Exception {

    private final String invoiceNo;

    public InvalidInvoiceException(String invoiceNo) {
        super("inventory.invoice.invalid");
        this.invoiceNo = invoiceNo;
    }

    public String getInvoiceNo() {
        return invoiceNo;
    }
}
