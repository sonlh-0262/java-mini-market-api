package com.minimarket.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import org.hibernate.validator.constraints.time.DurationMin;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "minimarket.jwt")
public record JwtProperties(String secret, @NotNull @DurationMin(seconds = 1) Duration ttl) {

    @AssertTrue(message = "JWT_SECRET phải dài ít nhất 32 byte")
    public boolean isSecretLongEnough() {
        return secret != null && secret.getBytes(StandardCharsets.UTF_8).length >= 32;
    }

    @Override
    public String toString() {
        return "JwtProperties[ttl=" + ttl + "]";
    }
}
