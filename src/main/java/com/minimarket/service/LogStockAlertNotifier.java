package com.minimarket.service;

import com.minimarket.entity.Product;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LogStockAlertNotifier implements StockAlertNotifier {

    private static final Logger log = LoggerFactory.getLogger(LogStockAlertNotifier.class);

    @Override
    public void notifyLowStock(Product product) {
        log.warn("[CẢNH BÁO] {} chỉ còn {}", product.getCode(), product.getQuantity());
    }
}
