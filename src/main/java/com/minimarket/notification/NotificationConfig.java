package com.minimarket.notification;

import com.minimarket.service.EmailStockAlertNotifier;
import com.minimarket.service.LogStockAlertNotifier;
import com.minimarket.service.StockAlertNotifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableAsync
@EnableScheduling
public class NotificationConfig {

    @Bean
    @ConditionalOnProperty(prefix = "minimarket.notification", name = "email-enabled", havingValue = "true")
    public StockAlertNotifier emailStockAlertNotifier() {
        return new EmailStockAlertNotifier();
    }

    @Bean
    @ConditionalOnProperty(prefix = "minimarket.notification", name = "email-enabled", havingValue = "false",
            matchIfMissing = true)
    public StockAlertNotifier logStockAlertNotifier() {
        return new LogStockAlertNotifier();
    }
}
