package com.minimarket.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assumptions.assumeThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.Environment;

class ProfileConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void noDatabaseIsConfiguredWhenNoProfileIsActive() {
        assumeThat(System.getenv("SPRING_PROFILES_ACTIVE")).isNull();

        runner.withSystemProperties("DB_URL=jdbc:mysql://db/shop", "DB_USERNAME=app", "DB_PASSWORD=from-env")
                .run(context -> {
                    Environment env = context.getEnvironment();
                    assertThat(env.getDefaultProfiles()).containsExactly("default");
                    assertThat(env.getProperty("spring.datasource.url")).isNull();
                    assertThat(env.getProperty("spring.jpa.hibernate.ddl-auto")).isNull();
                });
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "prod"})
    void missingPasswordIsEmptyInsteadOfPlaceholder(String profile) {
        assumeThat(System.getenv("DB_PASSWORD")).isNull();
        assumeThat(Path.of(".env")).doesNotExist();

        runner.withSystemProperties("spring.profiles.active=" + profile, "DB_URL=jdbc:mysql://db/shop",
                "DB_USERNAME=app").run(context ->
                assertThat(Binder.get(context.getEnvironment()).bind("spring.datasource.password", String.class).get())
                        .isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"dev", "prod"})
    void connectionPoolIsLargerThanRequestThreads(String profile) {
        runner.withSystemProperties("spring.profiles.active=" + profile, "DB_URL=jdbc:mysql://db/shop",
                "DB_USERNAME=app").run(context -> {
            Environment env = context.getEnvironment();
            int threads = env.getRequiredProperty("server.tomcat.threads.max", Integer.class);
            int connections = env.getRequiredProperty("spring.datasource.hikari.maximum-pool-size", Integer.class);
            assertThat(connections).isGreaterThan(threads);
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
