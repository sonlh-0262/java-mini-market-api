package com.minimarket.service;

import com.minimarket.entity.Product;
import org.springframework.stereotype.Component;

@Component
public class LogStockAlertNotifier implements StockAlertNotifier {

    @Override
    public void lowStock(Product product) {
        System.out.printf("[CẢNH BÁO] %s chỉ còn %d%n", product.getCode(), product.getQuantity());
    }
}
