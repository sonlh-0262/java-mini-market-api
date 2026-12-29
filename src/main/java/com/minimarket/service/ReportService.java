package com.minimarket.service;

import com.minimarket.config.VatProperties;
import com.minimarket.dto.VatReport;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    private final ProductService productService;
    private final ObjectProvider<InventoryReport> reportProvider;
    private final VatProperties vat;

    public ReportService(ProductService productService, ObjectProvider<InventoryReport> reportProvider,
                         VatProperties vat) {
        this.productService = productService;
        this.reportProvider = reportProvider;
        this.vat = vat;
    }

    public InventoryReport buildStockReport() {
        InventoryReport report = reportProvider.getObject();
        productService.findAll().forEach(report::addLine);
        return report;
    }

    public BigDecimal vatOf(Product product) {
        return product.getPrice().multiply(BigDecimal.valueOf(product.getQuantity()))
                .multiply(vat.rateFor(product.getType()))
                .setScale(0, RoundingMode.HALF_UP);
    }

    @PreAuthorize("hasRole('ADMIN')")
    public VatReport vatReport() {
        Map<ProductType, BigDecimal> byType = new EnumMap<>(ProductType.class);
        for (ProductType type : ProductType.values()) {
            byType.put(type, BigDecimal.ZERO);
        }
        productService.findAll().forEach(product -> byType.merge(product.getType(), vatOf(product), BigDecimal::add));
        return new VatReport(byType, byType.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add));
    }
}
