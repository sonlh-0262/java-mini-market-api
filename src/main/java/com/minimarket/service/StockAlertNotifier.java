package com.minimarket.service;

import com.minimarket.entity.Product;

@FunctionalInterface
public interface StockAlertNotifier {

    void notifyLowStock(Product product);
}
