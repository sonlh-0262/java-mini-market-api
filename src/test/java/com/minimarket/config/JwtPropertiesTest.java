package com.minimarket.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.validation.autoconfigure.ValidationAutoConfiguration;

class JwtPropertiesTest {

    private static final String SECRET_31_BYTES = "0123456789012345678901234567890";

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(ValidationAutoConfiguration.class))
            .withUserConfiguration(PropertiesConfig.class)
            .withPropertyValues("minimarket.jwt.secret=" + SECRET_31_BYTES + "1", "minimarket.jwt.ttl=30m");

    @Test
    void secretOf32BytesIsAccepted() {
        runner.run(context ->
                assertThat(context.getBean(JwtProperties.class).ttl()).isEqualTo(Duration.ofMinutes(30)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"minimarket.jwt.secret=", "minimarket.jwt.secret=" + SECRET_31_BYTES,
            "minimarket.jwt.ttl=", "minimarket.jwt.ttl=0s", "minimarket.jwt.ttl=30"})
    void invalidValueStopsStartup(String property) {
        runner.withPropertyValues(property).run(context -> assertThat(context).hasFailed());
    }

    @Test
    void shortSecretIsNotPrintedInError() {
        runner.withPropertyValues("minimarket.jwt.secret=" + SECRET_31_BYTES).run(context ->
                assertThat(context.getStartupFailure()).rootCause()
                        .hasMessageContaining("JWT_SECRET phải dài ít nhất 32 byte")
                        .hasMessageNotContaining(SECRET_31_BYTES));
    }

    @EnableConfigurationProperties(JwtProperties.class)
    static class PropertiesConfig {
    }
}
