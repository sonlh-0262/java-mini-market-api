package com.minimarket.service;

import com.minimarket.entity.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component("emailNotifier")
@Order(2)
public class EmailStockAlertNotifier implements StockAlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailStockAlertNotifier.class);

    @Override
    public void lowStock(Product product) {
        log.info("[EMAIL] Gửi quản lý kho: {} còn {}", product.getCode(), product.getQuantity());
    }
}
