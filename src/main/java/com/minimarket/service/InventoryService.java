package com.minimarket.service;

import com.minimarket.entity.Product;
import com.minimarket.repository.ProductRepository;
import java.util.NoSuchElementException;
import org.springframework.stereotype.Service;

@Service
public class InventoryService {

    private static final int LOW_STOCK_THRESHOLD = 5;

    private final ProductRepository productRepository;
    private final StockAlertNotifier notifier;

    public InventoryService(ProductRepository productRepository, StockAlertNotifier notifier) {
        this.productRepository = productRepository;
        this.notifier = notifier;
    }

    public Product importStock(String code, int qty) {
        if (qty <= 0) {
            throw new IllegalArgumentException("Số lượng nhập phải > 0");
        }
        Product product = find(code);
        product.setQuantity(product.getQuantity() + qty);
        return productRepository.save(product);
    }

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
        if (product.getQuantity() < LOW_STOCK_THRESHOLD) {
            notifier.lowStock(product);
        }
        return product;
    }

    private Product find(String code) {
        return productRepository.findByCode(code)
                .orElseThrow(() -> new NoSuchElementException("Không tìm thấy sản phẩm " + code));
    }
}
