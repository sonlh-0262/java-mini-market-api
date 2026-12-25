package com.minimarket;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.fixtures.SampleDataLoader;
import com.minimarket.repository.ProductRepository;
import jakarta.persistence.EntityManagerFactory;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class MiniMarketApiApplicationTest {

    @Autowired
    private ApplicationContext context;

    @Test
    void contextLoads() {
        assertEquals(1, context.getBeansOfType(DataSource.class).size());
        assertEquals(1, context.getBeansOfType(EntityManagerFactory.class).size());
    }

    @Test
    void testProfileDoesNotSeedData() {
        assertTrue(context.getBeansOfType(SampleDataLoader.class).isEmpty());
        assertEquals(0, context.getBean(ProductRepository.class).count());
    }
}
