package com.minimarket.fixtures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.entity.Product;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class DevDataSeederTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private DevDataSeeder seeder;

    @BeforeEach
    void setUp() {
        seeder = new DevDataSeeder(productRepository, categoryRepository, supplierRepository);
    }

    @AfterEach
    void tearDown() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            productRepository.deleteAllInBatch();
            supplierRepository.deleteAll();
            supplierRepository.flush();
            categoryRepository.deleteAllInBatch();
        });
    }

    @Test
    void seedTwiceCreatesFixtureOnce() {
        seeder.run();
        seeder.run();

        assertEquals(12, productRepository.count());
        assertEquals(3, categoryRepository.count());
        assertEquals(2, supplierRepository.count());
    }

    @Test
    void seedAddsOnlyMissingCodesAndKeepsExistingRows() {
        seeder.run();
        productRepository.delete(productRepository.findByCode("SS001").orElseThrow());
        Product milk = productRepository.findByCode("TP001").orElseThrow();
        milk.setQuantity(99);
        productRepository.save(milk);

        seeder.run();

        assertEquals(12, productRepository.count());
        assertTrue(productRepository.findByCode("SS001").isPresent());
        assertEquals(99, productRepository.findByCode("TP001").orElseThrow().getQuantity());
        assertEquals(3, categoryRepository.count());
        assertEquals(2, supplierRepository.count());
    }

    @Test
    void seedReusesExistingCategoriesAndSuppliers() {
        seeder.run();
        productRepository.deleteAllInBatch();

        seeder.run();

        assertEquals(12, productRepository.count());
        assertEquals(3, categoryRepository.count());
        assertEquals(2, supplierRepository.count());
    }
}
