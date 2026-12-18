package com.minimarket.fixtures;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.entity.Product;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestDataLabConfig.class)
class SampleDataSeederTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private SampleDataSeeder seeder;

    @BeforeEach
    void setUp() {
        seeder = new SampleDataSeeder(productRepository, categoryRepository, supplierRepository);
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
        seeder.seed();
        seeder.seed();

        assertEquals(12, productRepository.count());
        assertEquals(3, categoryRepository.count());
        assertEquals(2, supplierRepository.count());
    }

    @Test
    void seedAddsOnlyMissingCodesAndKeepsExistingRows() {
        seeder.seed();
        productRepository.delete(productRepository.findByCode("TP003").orElseThrow());
        Product milk = productRepository.findByCode("TP001").orElseThrow();
        milk.setQuantity(99);
        productRepository.save(milk);

        seeder.seed();

        assertEquals(12, productRepository.count());
        assertTrue(productRepository.findByCode("TP003").isPresent());
        assertEquals(99, productRepository.findByCode("TP001").orElseThrow().getQuantity());
        assertEquals(3, categoryRepository.count());
        assertEquals(2, supplierRepository.count());
    }

    @Test
    void seedReusesExistingCategoriesAndSuppliers() {
        seeder.seed();
        productRepository.deleteAllInBatch();

        seeder.seed();

        assertEquals(12, productRepository.count());
        assertEquals(3, categoryRepository.count());
        assertEquals(2, supplierRepository.count());
    }

    @Test
    void resetQuantitiesRestoresFixtureStock() {
        seeder.seed();
        Product milk = productRepository.findByCode("TP001").orElseThrow();
        milk.setQuantity(0);
        productRepository.save(milk);
        Product bowl = productRepository.findByCode("SS001").orElseThrow();
        bowl.setQuantity(1);
        productRepository.save(bowl);

        seeder.resetQuantities();

        assertEquals(12, productRepository.findByCode("TP001").orElseThrow().getQuantity());
        assertEquals(60, productRepository.findByCode("SS001").orElseThrow().getQuantity());
        assertEquals(12, productRepository.count());
    }
}
