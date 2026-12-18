package com.minimarket.config;

import com.mysql.cj.jdbc.MysqlDataSource;
import jakarta.persistence.EntityManagerFactory;
import java.util.Map;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.JpaTransactionManager;
import org.springframework.orm.jpa.LocalContainerEntityManagerFactoryBean;
import org.springframework.orm.jpa.vendor.HibernateJpaVendorAdapter;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;

@Configuration
@EnableJpaRepositories(basePackages = "com.minimarket.repository")
@EnableTransactionManagement
public class DataLabConfig {

    @Bean
    public DataSource dataSource() {
        var ds = new MysqlDataSource();
        ds.setURL(System.getenv().getOrDefault("DB_URL", "jdbc:mysql://localhost:3306/minimarket"));
        ds.setUser(System.getenv().getOrDefault("DB_USERNAME", "minimarket_app"));
        ds.setPassword(System.getenv("DB_PASSWORD"));
        return ds;
    }

    protected String ddlAuto() {
        return "update";
    }

    @Bean
    public LocalContainerEntityManagerFactoryBean entityManagerFactory(DataSource ds) {
        var f = new LocalContainerEntityManagerFactoryBean();
        f.setDataSource(ds);
        f.setPackagesToScan("com.minimarket.entity");
        f.setJpaVendorAdapter(new HibernateJpaVendorAdapter());
        f.setJpaPropertyMap(Map.of("hibernate.hbm2ddl.auto", ddlAuto(), "hibernate.show_sql", "true",
                "hibernate.generate_statistics", "true"));
        return f;
    }

    @Bean
    public PlatformTransactionManager transactionManager(EntityManagerFactory emf) {
        return new JpaTransactionManager(emf);
    }
}
