package com.minimarket.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.minimarket.entity.ProductType;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

class VatPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(PropertiesConfig.class)
            .withPropertyValues("minimarket.vat.food=0.05", "minimarket.vat.crockery=0.08",
                    "minimarket.vat.electronics=0.10",
                    "minimarket.jwt.secret=test-only-secret-not-for-real-use-1234", "minimarket.jwt.ttl=30m");

    @Test
    void rateIsSelectedByType() {
        runner.run(context -> {
            VatProperties vat = context.getBean(VatProperties.class);
            assertThat(vat.rateFor(ProductType.FOOD)).isEqualByComparingTo("0.05");
            assertThat(vat.rateFor(ProductType.CROCKERY)).isEqualByComparingTo("0.08");
            assertThat(vat.rateFor(ProductType.ELECTRONICS)).isEqualByComparingTo("0.10");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1"})
    void boundaryRateIsAccepted(String rate) {
        runner.withPropertyValues("minimarket.vat.food=" + rate).run(context ->
                assertThat(context.getBean(VatProperties.class).food()).isEqualByComparingTo(new BigDecimal(rate)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"minimarket.vat.food=1.5", "minimarket.vat.food=-0.01", "minimarket.vat.food=",
            "minimarket.stock.low-threshold=-1", "minimarket.stock.highlight-threshold=-1"})
    void invalidValueStopsStartup(String property) {
        runner.withPropertyValues(property).run(context -> assertThat(context).hasFailed());
    }

    @ConfigurationPropertiesScan
    static class PropertiesConfig {
    }
}
