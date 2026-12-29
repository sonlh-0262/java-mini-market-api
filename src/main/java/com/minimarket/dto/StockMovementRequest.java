package com.minimarket.dto;

import com.minimarket.entity.StockMovementType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record StockMovementRequest(
        @NotNull StockMovementType type,
        @NotNull Long productId,
        @NotNull @Positive Integer quantity) {
}
