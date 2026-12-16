package com.minimarket.service;

import com.minimarket.entity.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Primary
@Order(1)
public class LogStockAlertNotifier implements StockAlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(LogStockAlertNotifier.class);

    @Override
    public void lowStock(Product product) {
        log.warn("[CẢNH BÁO] {} chỉ còn {}", product.getCode(), product.getQuantity());
    }
}
