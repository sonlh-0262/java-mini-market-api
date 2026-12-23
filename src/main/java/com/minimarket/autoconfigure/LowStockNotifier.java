package com.minimarket.autoconfigure;

public interface LowStockNotifier {

    void check(String productCode, int quantity);
}
