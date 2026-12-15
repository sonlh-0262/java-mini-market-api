package com.minimarket.service;

import com.minimarket.aspect.Audited;
import com.minimarket.entity.Product;
import com.minimarket.repository.ProductRepository;
import java.util.Map;
import java.util.NoSuchElementException;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final StockAlertNotifier notifier;
    private final int lowStockThreshold;

    public InventoryService(ProductRepository productRepository,
                            @Qualifier("emailStockAlertNotifier") StockAlertNotifier notifier,
                            @Value("${minimarket.low-stock-threshold}") int lowStockThreshold) {
        this.productRepository = productRepository;
        this.notifier = notifier;
        this.lowStockThreshold = lowStockThreshold;
    }

    @Audited(action = "IMPORT")
    public Product importStock(String code, int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("Số lượng nhập phải > 0");
        }
        Product product = find(code);
        product.setQuantity(product.getQuantity() + qty);
        return productRepository.save(product);
    }

    @Audited(action = "EXPORT")
    public Product exportStock(String code, int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("Số lượng xuất phải > 0");
        }
        Product product = find(code);
        if (product.getQuantity() < qty) {
            throw new IllegalStateException("Không đủ tồn kho %s: còn %d, yêu cầu %d"
                    .formatted(product.getCode(), product.getQuantity(), qty));
        }
        product.setQuantity(product.getQuantity() - qty);
        productRepository.save(product);
        if (product.getQuantity() < lowStockThreshold) {
            notifier.lowStock(product);
        }
        return product;
    }

    public void exportBatch(Map<String, Integer> items) {
        items.forEach((code, qty) -> this.exportStock(code, qty));
    }

    private Product find(String code) {
        return productRepository.findByCodeIgnoreCase(code)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy sản phẩm " + code));
    }
}
