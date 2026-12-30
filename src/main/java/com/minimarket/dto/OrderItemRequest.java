package com.minimarket.dto;

import com.minimarket.entity.Product;
import com.minimarket.entity.ProductCodes;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

public record OrderItemRequest(
        @NotNull @Pattern(regexp = ProductCodes.FORMAT) String productCode,
        @NotNull @Positive Integer quantity) {

    public OrderItemRequest {
        productCode = Product.normalizeCode(productCode);
    }
}
