package com.minimarket.service;

import com.minimarket.aspect.Audited;
import com.minimarket.autoconfigure.LowStockProperties;
import com.minimarket.dto.CategoryStockReport;
import com.minimarket.dto.StockChange;
import com.minimarket.entity.Product;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.ProductRepository;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final ProductService productService;
    private final ApplicationEventPublisher events;
    private final LowStockProperties lowStockProperties;
    private final StockAlertNotifier notifier;

    public InventoryService(ProductRepository productRepository,
                            ProductService productService,
                            ApplicationEventPublisher events,
                            LowStockProperties lowStockProperties,
                            StockAlertNotifier notifier) {
        this.productRepository = productRepository;
        this.productService = productService;
        this.events = events;
        this.lowStockProperties = lowStockProperties;
        this.notifier = notifier;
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
        if (product.getQuantity() < lowStockProperties.threshold()) {
            events.publishEvent(new LowStockEvent(product));
        }
        return new StockChange(product.getCode(), product.getQuantity() + qty, product.getQuantity());
    }

    @TransactionalEventListener
    public void sendLowStockAlert(LowStockEvent event) {
        notifier.notifyLowStock(event.product());
    }

    public List<Product> findLowStockProducts() {
        return productRepository.findByQuantityLessThanOrderByQuantityAsc(lowStockProperties.threshold());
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
