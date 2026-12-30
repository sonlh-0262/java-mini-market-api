package com.minimarket.web;

import com.minimarket.dto.StockChange;
import com.minimarket.dto.StockMovementRequest;
import com.minimarket.exception.InvalidInvoiceException;
import com.minimarket.service.StockMovementService;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stock-movements")
public class StockMovementController {

    private final StockMovementService stockMovementService;

    public StockMovementController(StockMovementService stockMovementService) {
        this.stockMovementService = stockMovementService;
    }

    @PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public StockChange move(@Valid @RequestBody StockMovementRequest request, Authentication authentication)
            throws InvalidInvoiceException {
        return stockMovementService.move(request, authentication.getName());
    }
}
