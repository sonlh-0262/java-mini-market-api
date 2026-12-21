package com.minimarket.service;

import com.minimarket.aspect.Audited;
import com.minimarket.dto.CategoryStockReport;
import com.minimarket.dto.StockChange;
import com.minimarket.entity.Product;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.ProductRepository;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final ProductService productService;
    private final StockAlertNotifier notifier;
    private final int lowStockThreshold;

    public InventoryService(ProductRepository productRepository,
                            ProductService productService,
                            @Qualifier("emailStockAlertNotifier") StockAlertNotifier notifier,
                            @Value("${minimarket.low-stock-threshold}") int lowStockThreshold) {
        this.productRepository = productRepository;
        this.productService = productService;
        this.notifier = notifier;
        this.lowStockThreshold = lowStockThreshold;
    }

    @Audited(action = "IMPORT")
    @Transactional
    public StockChange importStock(String code, int qty) {
        if (qty <= 0) {
            throw new BusinessException("inventory.import.qty-positive");
        }
        if (productRepository.increaseStock(Product.normalizeCode(code), qty) == 0) {
            throw new BusinessException("product.not-found", code);
        }
        Product product = productService.getByCode(code);
        return new StockChange(product.getCode(), product.getQuantity() - qty, product.getQuantity());
    }

    @Audited(action = "EXPORT")
    @Transactional
    public StockChange exportStock(String code, int qty) {
        if (qty <= 0) {
            throw new BusinessException("inventory.export.qty-positive");
        }
        if (productRepository.decreaseStock(Product.normalizeCode(code), qty) == 0) {
            Product product = productService.getByCode(code);
            throw new BusinessException("inventory.stock.insufficient",
                    product.getCode(), product.getQuantity(), qty);
        }
        Product product = productService.getByCode(code);
        if (product.getQuantity() < lowStockThreshold) {
            notifier.lowStock(product);
        }
        return new StockChange(product.getCode(), product.getQuantity() + qty, product.getQuantity());
    }

    public List<String> stockReport() {
        return productRepository.stockReportByCategory().stream()
                .map(InventoryService::formatLine)
                .toList();
    }

    private static String formatLine(CategoryStockReport row) {
        return "%s | %d | %d | %s".formatted(row.categoryName(), row.productCount(),
                row.totalQuantity(), row.stockValue().toPlainString());
    }

    @Transactional
    public void exportBatch(Map<String, Integer> items) {
        items.forEach((code, qty) -> this.exportStock(code, qty));
    }
}
