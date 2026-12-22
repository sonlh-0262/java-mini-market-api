package com.minimarket.repository;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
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
                () -> new AnnotationConfigApplicationContext(TestDataLabConfig.class, NameTypoConfig.class).close());

        Throwable cause = NestedExceptionUtils.getMostSpecificCause(ex);
        assertInstanceOf(PropertyReferenceException.class, cause);
        assertTrue(cause.getMessage().contains("No property 'nam' found for type 'Product'"), cause.getMessage());
    }

    @Test
    void enumTypeIsNotEntityAttribute() {
        try (var ctx = new AnnotationConfigApplicationContext(TestDataLabConfig.class, TypeCountConfig.class)) {
            TypeCountRepository repository = ctx.getBean(TypeCountRepository.class);

            var ex = assertThrows(BadJpqlGrammarException.class, () -> repository.countByType(ProductType.FOOD));
            assertTrue(ex.getMessage().contains("Could not resolve attribute 'type'"), ex.getMessage());
        }
    }

    interface NameTypoRepository extends Repository<Product, Long> {

        List<Product> findByNam(String name);
    }

    interface TypeCountRepository extends Repository<Product, Long> {

        long countByType(ProductType type);
    }

    @EnableJpaRepositories(considerNestedRepositories = true,
            includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = NameTypoRepository.class))
    static class NameTypoConfig {
    }

    @EnableJpaRepositories(considerNestedRepositories = true,
            includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = TypeCountRepository.class))
    static class TypeCountConfig {
    }
}
