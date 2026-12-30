package com.minimarket.config;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "minimarket.cors")
public record CorsProperties(@DefaultValue List<String> allowedOrigins) {
}
