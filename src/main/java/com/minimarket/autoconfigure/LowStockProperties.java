package com.minimarket.autoconfigure;

import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties("minimarket.low-stock")
public record LowStockProperties(boolean enabled, @DefaultValue("5") @PositiveOrZero int threshold) {
}
