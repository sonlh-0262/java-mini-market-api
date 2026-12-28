package com.minimarket.config;

import jakarta.validation.constraints.Min;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "minimarket.stock")
public record StockProperties(
        @DefaultValue("5") @Min(0) int lowThreshold,
        @DefaultValue("3") @Min(0) int expiryWarningDays,
        @DefaultValue("PT10M") Duration scanInterval) {
}
