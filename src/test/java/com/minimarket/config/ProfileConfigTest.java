package com.minimarket.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.Environment;

class ProfileConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void devIsUsedWhenNoProfileIsActive() {
        runner.run(context -> {
            Environment env = context.getEnvironment();
            assertThat(env.getDefaultProfiles()).containsExactly("dev");
            assertThat(env.getProperty("spring.jpa.show-sql")).isEqualTo("true");
            assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("update");
        });
    }

    @Test
    void prodGroupLoadsDatabaseAndLogConfig() {
        runner.withSystemProperties("spring.profiles.active=prod", "DB_URL=jdbc:mysql://db/shop",
                "DB_USERNAME=app", "DB_PASSWORD=from-env").run(context -> {
            Environment env = context.getEnvironment();
            assertThat(env.getActiveProfiles()).containsExactly("prod", "prod-db", "prod-log");
            assertThat(env.getProperty("logging.file.name")).isEqualTo("logs/mini-market-api.log");
            assertThat(env.getProperty("spring.datasource.url")).isEqualTo("jdbc:mysql://db/shop");
            assertThat(env.getProperty("spring.datasource.username")).isEqualTo("app");
            assertThat(env.getProperty("spring.datasource.password")).isEqualTo("from-env");
            assertThat(env.getProperty("spring.jpa.show-sql")).isEqualTo("false");
            assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        });
    }
}
