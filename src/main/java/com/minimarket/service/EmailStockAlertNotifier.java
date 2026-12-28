package com.minimarket.service;

import com.minimarket.entity.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;

public class EmailStockAlertNotifier implements StockAlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(EmailStockAlertNotifier.class);

    @Async
    @Override
    public void notifyLowStock(Product product) {
        log.info("[EMAIL] Gửi quản lý kho: {} còn {} (thread {})", product.getCode(), product.getQuantity(),
                Thread.currentThread().getName());
    }
}
