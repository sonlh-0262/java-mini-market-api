package com.minimarket.service;

import com.minimarket.dto.StockChange;
import com.minimarket.dto.StockMovementRequest;
import com.minimarket.exception.InvalidInvoiceException;
import org.springframework.stereotype.Service;

@Service
public class StockMovementService {

    private final InventoryService inventoryService;

    public StockMovementService(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    public StockChange move(StockMovementRequest request, String username) throws InvalidInvoiceException {
        Long productId = request.productId();
        int quantity = request.quantity();
        String invoiceNo = request.supplierInvoiceNo();
        return switch (request.type()) {
            case IN -> invoiceNo == null
                    ? inventoryService.stockIn(productId, quantity, username)
                    : inventoryService.stockInWithInvoice(productId, quantity, username, invoiceNo);
            case OUT -> inventoryService.stockOut(productId, quantity, username);
        };
    }
}
