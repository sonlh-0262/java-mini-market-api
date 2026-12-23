package com.minimarket.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import java.math.BigDecimal;

public record ProductResponse(Long id, String code, String name, ProductType type, int quantity,
                              BigDecimal price, BigDecimal vatRate, Long categoryId,
                              @JsonIgnore long version) {

    public static ProductResponse from(Product product) {
        return new ProductResponse(product.getId(), product.getCode(), product.getName(), product.getType(),
                product.getQuantity(), product.getPrice(), product.vatRate(), product.getCategory().getId(),
                product.getVersion());
    }
}
