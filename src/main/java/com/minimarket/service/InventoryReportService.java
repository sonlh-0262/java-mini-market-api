package com.minimarket.service;

import com.minimarket.config.StockProperties;
import com.minimarket.dto.ProductResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class InventoryReportService {

    private final ProductService productService;
    private final StockProperties stock;

    public InventoryReportService(ProductService productService, StockProperties stock) {
        this.productService = productService;
        this.stock = stock;
    }

    public Page<ProductResponse> lowStock(Integer threshold, Pageable pageable) {
        int limit = threshold == null ? stock.lowThreshold() : threshold;
        return productService.findByQuantityLessThan(limit, pageable);
    }
}
