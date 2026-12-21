package com.minimarket.service;

import com.minimarket.entity.Product;

public record LowStockEvent(Product product) {
}
