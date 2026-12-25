package com.minimarket.repository;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.core.NestedExceptionUtils;
import org.springframework.data.core.PropertyReferenceException;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.jpa.repository.query.BadJpqlGrammarException;
import org.springframework.data.repository.Repository;

class DerivedQueryStartupTest {

    @Test
    void misspelledPropertyStopsContext() {
        Exception ex = assertThrows(Exception.class,
                () -> run(NameTypoConfig.class).close());

        Throwable cause = NestedExceptionUtils.getMostSpecificCause(ex);
        assertInstanceOf(PropertyReferenceException.class, cause);
        assertTrue(cause.getMessage().contains("No property 'nam' found for type 'Product'"), cause.getMessage());
    }

    @Test
    void enumTypeIsNotEntityAttribute() {
        try (var ctx = run(TypeCountConfig.class)) {
            TypeCountRepository repository = ctx.getBean(TypeCountRepository.class);

            var ex = assertThrows(BadJpqlGrammarException.class, () -> repository.countByType(ProductType.FOOD));
            assertTrue(ex.getMessage().contains("Could not resolve attribute 'type'"), ex.getMessage());
        }
    }

    private static ConfigurableApplicationContext run(Class<?> config) {
        return new SpringApplicationBuilder(config)
                .web(WebApplicationType.NONE)
                .profiles("test")
                .run();
    }

    interface NameTypoRepository extends Repository<Product, Long> {

        List<Product> findByNam(String name);
    }

    interface TypeCountRepository extends Repository<Product, Long> {

        long countByType(ProductType type);
    }

    @EnableAutoConfiguration
    @EntityScan("com.minimarket.entity")
    @EnableJpaRepositories(considerNestedRepositories = true,
            includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = NameTypoRepository.class))
    static class NameTypoConfig {
    }

    @EnableAutoConfiguration
    @EntityScan("com.minimarket.entity")
    @EnableJpaRepositories(considerNestedRepositories = true,
            includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = TypeCountRepository.class))
    static class TypeCountConfig {
    }
}
