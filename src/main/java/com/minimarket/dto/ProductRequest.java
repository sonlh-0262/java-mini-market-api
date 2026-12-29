package com.minimarket.dto;

import com.minimarket.entity.Product;
import com.minimarket.entity.ProductCodes;
import com.minimarket.entity.ProductType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ProductRequest(
        @NotNull @Pattern(regexp = ProductCodes.FORMAT) String code,
        @NotBlank @Size(max = 100) String name,
        @NotNull ProductType type,
        @NotNull @PositiveOrZero Integer quantity,
        @NotNull @Positive @Digits(integer = 10, fraction = 2) BigDecimal price,
        @NotNull Long categoryId,
        LocalDate mfgDate,
        LocalDate expDate,
        Long supplierId,
        @Size(max = 100) String producer,
        LocalDate importDate,
        @PositiveOrZero Integer warrantyMonths,
        @PositiveOrZero Double powerKw) {

    public ProductRequest {
        code = Product.normalizeCode(code);
    }
}
