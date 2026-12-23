package com.minimarket.autoconfigure;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class LogLowStockNotifier implements LowStockNotifier {

    private static final Logger log = LoggerFactory.getLogger(LogLowStockNotifier.class);

    private final int threshold;

    public LogLowStockNotifier(int threshold) {
        this.threshold = threshold;
    }

    @Override
    public void check(String productCode, int quantity) {
        if (quantity < threshold) {
            log.warn("Hàng {} sắp hết: còn {} (ngưỡng {})", productCode, quantity, threshold);
        }
    }
}
