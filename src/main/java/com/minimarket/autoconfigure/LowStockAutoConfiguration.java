package com.minimarket.autoconfigure;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@ConditionalOnProperty(prefix = "minimarket.low-stock", name = "enabled", havingValue = "true")
@EnableConfigurationProperties(LowStockProperties.class)
public class LowStockAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public LowStockNotifier lowStockNotifier(LowStockProperties properties) {
        return new LogLowStockNotifier(properties.threshold());
    }
}
