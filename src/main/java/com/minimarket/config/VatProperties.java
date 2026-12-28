package com.minimarket.config;

import com.minimarket.entity.ProductType;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "minimarket.vat")
public record VatProperties(
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") BigDecimal food,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") BigDecimal crockery,
        @NotNull @DecimalMin("0.0") @DecimalMax("1.0") BigDecimal electronics) {

    public BigDecimal rateFor(ProductType type) {
        return switch (type) {
            case FOOD -> food;
            case CROCKERY -> crockery;
            case ELECTRONICS -> electronics;
        };
    }
}
