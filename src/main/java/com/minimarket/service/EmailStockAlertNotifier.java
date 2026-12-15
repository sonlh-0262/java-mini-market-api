package com.minimarket.service;

import com.minimarket.entity.Product;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(2)
public class EmailStockAlertNotifier implements StockAlertNotifier {

    @Override
    public void lowStock(Product product) {
        System.out.printf("[EMAIL] Gửi quản lý kho: %s còn %d%n", product.getCode(), product.getQuantity());
    }
}
