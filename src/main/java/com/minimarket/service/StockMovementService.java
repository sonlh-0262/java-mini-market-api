package com.minimarket.service;

import com.minimarket.dto.StockChange;
import com.minimarket.dto.StockMovementRequest;
import org.springframework.stereotype.Service;

@Service
public class StockMovementService {

    private final InventoryService inventoryService;

    public StockMovementService(InventoryService inventoryService) {
        this.inventoryService = inventoryService;
    }

    public StockChange move(StockMovementRequest request) {
        return switch (request.type()) {
            case IN -> inventoryService.importStock(request.productId(), request.quantity());
            case OUT -> inventoryService.exportStock(request.productId(), request.quantity());
        };
    }
}
