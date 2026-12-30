package com.minimarket.dto;

public record StockOutRequest(Long productId, int quantity) {
}
