package com.minimarket.service;

public record QuantityChangedEvent(String productCode, int quantity) {
}
