package com.minimarket.autoconfigure;

import com.minimarket.config.StockProperties;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

@AutoConfiguration
@EnableConfigurationProperties(StockProperties.class)
public class LowStockAutoConfiguration {

    @Bean
    @ConditionalOnProperty(prefix = "minimarket.low-stock", name = "enabled", havingValue = "true")
    @ConditionalOnMissingBean
    public LowStockNotifier lowStockNotifier(StockProperties stock) {
        return new LogLowStockNotifier(stock.lowThreshold());
    }
}
