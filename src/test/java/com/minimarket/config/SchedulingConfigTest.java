package com.minimarket.config;

import static org.assertj.core.api.Assertions.assertThat;

import net.javacrumbs.shedlock.core.LockProvider;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.DataSourceInitializationAutoConfiguration;
import org.springframework.boot.jdbc.autoconfigure.JdbcTemplateAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SchedulingConfigTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(DataSourceAutoConfiguration.class,
                    DataSourceInitializationAutoConfiguration.class, JdbcTemplateAutoConfiguration.class))
            .withUserConfiguration(SchedulingConfig.class)
            .withPropertyValues("spring.datasource.generate-unique-name=true");

    @Test
    void missingLockTableStopsStartup() {
        runner.run(context -> assertThat(context).getFailure().hasMessageContaining("shedlock"));
    }

    @Test
    void startsWhenLockTableExists() {
        runner.withPropertyValues("spring.sql.init.schema-locations=classpath:shedlock.sql")
                .run(context -> assertThat(context).hasSingleBean(LockProvider.class));
    }
}
