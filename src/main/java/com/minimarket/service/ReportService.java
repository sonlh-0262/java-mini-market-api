package com.minimarket.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    private final ProductService productService;
    private final ObjectProvider<InventoryReport> reportProvider;

    public ReportService(ProductService productService, ObjectProvider<InventoryReport> reportProvider) {
        this.productService = productService;
        this.reportProvider = reportProvider;
    }

    public InventoryReport buildStockReport() {
        InventoryReport report = reportProvider.getObject();
        productService.findAll().forEach(report::addLine);
        return report;
    }
}
