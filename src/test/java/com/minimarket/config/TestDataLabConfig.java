package com.minimarket.config;

import com.mysql.cj.jdbc.MysqlDataSource;
import java.util.UUID;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseBuilder;
import org.springframework.jdbc.datasource.embedded.EmbeddedDatabaseType;

@Configuration
public class TestDataLabConfig extends DataLabConfig {

    private static final String TEST_DB_URL = "TEST_DB_URL";

    @Override
    @Bean
    public DataSource dataSource() {
        String url = System.getenv(TEST_DB_URL);
        if (url == null) {
            return new EmbeddedDatabaseBuilder()
                    .setType(EmbeddedDatabaseType.H2)
                    .setName("test-" + UUID.randomUUID())
                    .build();
        }
        var ds = new MysqlDataSource();
        ds.setURL(url);
        ds.setUser(System.getenv("TEST_DB_USERNAME"));
        ds.setPassword(System.getenv("TEST_DB_PASSWORD"));
        return ds;
    }

    @Override
    protected String ddlAuto() {
        return System.getenv(TEST_DB_URL) == null ? "create-drop" : "create";
    }
}
