package com.minimarket.service;

import com.minimarket.exception.InvalidInvoiceException;
import org.springframework.stereotype.Component;

@Component
public class InvoiceVerifier {

    public void verify(String invoiceNo) throws InvalidInvoiceException {
        if (invoiceNo.isBlank() || invoiceNo.strip().startsWith("ERR")) {
            throw new InvalidInvoiceException(invoiceNo);
        }
    }
}
