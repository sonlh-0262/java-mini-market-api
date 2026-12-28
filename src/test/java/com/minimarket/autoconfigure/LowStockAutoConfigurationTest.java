package com.minimarket.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import com.minimarket.config.StockProperties;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class LowStockAutoConfigurationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(LowStockAutoConfiguration.class));

    @Test
    void notifierIsNotCreatedWhenFlagIsMissing() {
        runner.run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(LowStockNotifier.class));
    }

    @Test
    void defaultNotifierIsCreatedWhenEnabled() {
        runner.withPropertyValues("minimarket.low-stock.enabled=true").run(context -> {
            assertThat(context).hasSingleBean(LogLowStockNotifier.class);
            assertThat(context.getBean(StockProperties.class).lowThreshold()).isEqualTo(5);
        });
    }

    @Test
    void defaultNotifierBacksOffWhenCustomBeanExists() {
        LowStockNotifier custom = (productCode, quantity) -> { };

        runner.withPropertyValues("minimarket.low-stock.enabled=true")
                .withBean("customNotifier", LowStockNotifier.class, () -> custom)
                .run(context -> assertThat(context.getBean(LowStockNotifier.class)).isSameAs(custom));
    }

    @Test
    void negativeThresholdStopsStartup() {
        runner.withPropertyValues("minimarket.low-stock.enabled=true", "minimarket.stock.low-threshold=-1")
                .run(context -> assertThat(context).hasFailed());
    }
}
