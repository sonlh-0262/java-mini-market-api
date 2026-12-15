package com.minimarket.service;

import com.minimarket.entity.Product;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Primary
@Order(1)
public class LogStockAlertNotifier implements StockAlertNotifier {

    @Override
    public void lowStock(Product product) {
        System.out.printf("[CẢNH BÁO] %s chỉ còn %d%n", product.getCode(), product.getQuantity());
    }
}
