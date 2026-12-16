package com.minimarket.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.entity.Category;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.BusinessException;
import com.minimarket.fixtures.M2Fixture;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestDataLabConfig.class)
class JpaMappingTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private DataSource dataSource;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private TransactionTemplate tx;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        M2Fixture.load(productRepository, categoryRepository, supplierRepository);
    }

    @AfterEach
    void tearDown() {
        tx.executeWithoutResult(status -> {
            productRepository.deleteAllInBatch();
            supplierRepository.deleteAll();
            supplierRepository.flush();
            categoryRepository.deleteAllInBatch();
        });
    }

    @Test
    void fixtureIsSplitByTypeInSingleTable() {
        Map<String, Long> counts = new TreeMap<>();
        new JdbcTemplate(dataSource).query("select type, count(*) from products group by type",
                rs -> {
                    counts.put(rs.getString(1), rs.getLong(2));
                });

        assertEquals(Map.of("FOOD", 5L, "CROCKERY", 4L, "ELECTRONICS", 3L), counts);
        assertEquals(12, productRepository.count());
    }

    @Test
    void subclassesReportTypeAndVat() {
        Product milk = productRepository.findByCodeIgnoreCase("TP001").orElseThrow();
        Product cooker = productRepository.findByCodeIgnoreCase("DM001").orElseThrow();

        assertEquals(ProductType.FOOD, milk.getType());
        assertEquals(0, new BigDecimal("19200").compareTo(milk.vatAmount()));
        assertEquals(ProductType.ELECTRONICS, cooker.getType());
        assertEquals(0, new BigDecimal("258000").compareTo(cooker.vatAmount()));
    }

    @Test
    void invalidDataRollsBackWholeTransaction() {
        Category category = categoryRepository.findAll().getFirst();

        assertThrows(BusinessException.class, () -> tx.executeWithoutResult(status -> {
            productRepository.save(new Food("TP099", "Nước cam", 10, new BigDecimal("20000"), category,
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null));
            new Electronics("DM099", "Lỗi", 1, new BigDecimal("1000"), category, -1, 0.5);
        }));

        assertFalse(productRepository.existsByCode("TP099"));
        assertEquals(12, productRepository.count());
    }
}
