package com.minimarket.dto;

import com.minimarket.entity.StockMovementType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record StockMovementRequest(
        @NotNull StockMovementType type,
        @NotNull Long productId,
        @NotNull @Positive Integer quantity,
        @Size(max = 50) @Pattern(regexp = "\\P{Cc}*") String supplierInvoiceNo) {
}
