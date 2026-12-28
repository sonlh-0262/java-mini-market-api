package com.minimarket.service;

import com.minimarket.config.StockProperties;
import com.minimarket.config.VatProperties;
import com.minimarket.dto.ProductResponse;
import com.minimarket.dto.VatReport;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;

@Service
public class ReportService {

    private final ProductService productService;
    private final ObjectProvider<InventoryReport> reportProvider;
    private final VatProperties vat;
    private final StockProperties stock;

    public ReportService(ProductService productService, ObjectProvider<InventoryReport> reportProvider,
                         VatProperties vat, StockProperties stock) {
        this.productService = productService;
        this.reportProvider = reportProvider;
        this.vat = vat;
        this.stock = stock;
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

    public Page<ProductResponse> lowStock(Pageable pageable) {
        return productService.findByQuantityLessThan(stock.lowThreshold(), pageable);
    }
}
