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
import com.minimarket.entity.Supplier;
import com.minimarket.exception.BusinessException;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.service.ProductService;
import java.math.BigDecimal;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import javax.sql.DataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {TestDataLabConfig.class, ProductService.class})
class JpaMappingTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductService productService;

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
    void schemaHasForeignKeyAndJoinTables() throws SQLException {
        try (var connection = dataSource.getConnection()) {
            var metadata = connection.getMetaData();
            List<String> foreignKeyTables = new ArrayList<>();
            try (var keys = metadata.getImportedKeys(connection.getCatalog(), null, findTable(metadata, "products"))) {
                while (keys.next()) {
                    foreignKeyTables.add(keys.getString("PKTABLE_NAME").toLowerCase());
                }
            }
            assertTrue(foreignKeyTables.contains("categories"));
            assertTrue(foreignKeyTables.contains("suppliers"));
            assertFalse(findTable(metadata, "supplier_categories").isEmpty());
            assertFalse(findTable(metadata, "supplier_phones").isEmpty());
        }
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

    @Test
    void categoryAddProductSetsOwningSide() {
        Long categoryId = tx.execute(status -> {
            Category drinks = categoryRepository.save(new Category("Đồ uống", "Nước giải khát"));
            drinks.addProduct(new Food("TP099", "Nước cam", 10, new BigDecimal("20000"), drinks,
                    LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null));
            productRepository.saveAll(drinks.getProducts());
            return drinks.getId();
        });

        tx.executeWithoutResult(status -> {
            Category drinks = categoryRepository.findById(categoryId).orElseThrow();
            assertEquals("Nước giải khát", drinks.getDescription());
            assertEquals(List.of("TP099"), drinks.getProducts().stream().map(Product::getCode).toList());
            assertEquals(drinks, drinks.getProducts().getFirst().getCategory());
        });
    }

    @Test
    void supplierMapsPhonesCategoriesAndFoods() {
        Long supplierId = tx.execute(status -> {
            Supplier dairy = supplierRepository.findAll().stream()
                    .filter(s -> s.getName().equals("Sữa Việt")).findFirst().orElseThrow();
            dairy.getPhones().add("028-1111-0001");
            dairy.getPhones().add("028-1111-0002");
            dairy.getCategories().add(categoryRepository.findAll().stream()
                    .filter(c -> c.getName().equals("Thực phẩm")).findFirst().orElseThrow());
            return dairy.getId();
        });

        tx.executeWithoutResult(status -> {
            Supplier dairy = supplierRepository.findById(supplierId).orElseThrow();
            assertEquals(Set.of("028-1111-0001", "028-1111-0002"), dairy.getPhones());
            assertEquals(1, dairy.getCategories().size());
            assertEquals(Set.of("TP001", "TP005"),
                    Set.copyOf(dairy.getFoods().stream().map(Food::getCode).toList()));
        });
    }

    @Test
    void findByCategoryNameAndPagedFindByCategoryId() {
        assertEquals(5, productRepository.findByCategoryName("Thực phẩm").size());

        Long foodId = categoryId("Thực phẩm");
        Page<Product> page = productRepository.findByCategoryId(foodId, PageRequest.of(0, 2));

        assertEquals(5, page.getTotalElements());
        assertEquals(2, page.getContent().size());
        assertEquals(3, page.getTotalPages());
    }

    @Test
    void deletingCategoryWithProductsIsRejected() {
        Category food = categoryRepository.findById(categoryId("Thực phẩm")).orElseThrow();

        assertThrows(DataIntegrityViolationException.class, () -> tx.executeWithoutResult(status -> {
            categoryRepository.delete(food);
            categoryRepository.flush();
        }));

        assertEquals(12, productRepository.count());
        assertEquals(3, categoryRepository.count());
    }

    @Test
    void searchMatchesProductNameOrCategoryName() {
        Page<Product> byProduct = productRepository.search("Sữa", PageRequest.of(0, 10));
        Page<Product> byCategory = productRepository.search("Điện", PageRequest.of(0, 10));

        assertEquals(Set.of("TP001", "TP005"), codes(byProduct));
        assertEquals(Set.of("DM001", "DM002", "DM003"), codes(byCategory));
    }

    @Test
    void lowStockNativeUsesCountQueryForPaging() {
        Page<Product> page = productRepository.findLowStockNative(10, PageRequest.of(0, 2));

        assertEquals(List.of("DM001", "TP005"), page.getContent().stream().map(Product::getCode).toList());
        assertEquals(4, page.getTotalElements());
    }

    @Test
    void increasePriceUpdatesWholeCategoryInOneStatement() {
        Long electronicsId = categoryId("Điện máy");

        int updated = productService.increasePrice(electronicsId, 10);

        assertEquals(3, updated);
        assertEquals(0, new BigDecimal("1419000").compareTo(price("DM001")));
        assertEquals(0, new BigDecimal("495000").compareTo(price("DM002")));
        assertEquals(0, new BigDecimal("715000").compareTo(price("DM003")));
        assertEquals(0, new BigDecimal("32000").compareTo(price("TP001")));
    }

    @Test
    void increasePriceRejectsNonPositiveResultingPrice() {
        Long electronicsId = categoryId("Điện máy");

        var ex = assertThrows(BusinessException.class, () -> productService.increasePrice(electronicsId, -100));

        assertEquals("product.price.positive", ex.getKey());
        assertEquals(0, new BigDecimal("1290000").compareTo(price("DM001")));
    }

    @Test
    void modifyingQueryOutsideTransactionIsRejected() {
        Long electronicsId = categoryId("Điện máy");

        var ex = assertThrows(InvalidDataAccessApiUsageException.class,
                () -> productRepository.increasePrice(electronicsId, new BigDecimal("1.10")));

        assertTrue(ex.getMessage().contains("No active transaction for update or delete query"), ex.getMessage());
        assertEquals(0, new BigDecimal("1290000").compareTo(price("DM001")));
    }

    private Long categoryId(String name) {
        return categoryRepository.findAll().stream()
                .filter(c -> c.getName().equals(name)).findFirst().orElseThrow().getId();
    }

    private BigDecimal price(String code) {
        return productRepository.findByCodeIgnoreCase(code).orElseThrow().getPrice();
    }

    private static Set<String> codes(Page<Product> page) {
        return Set.copyOf(page.getContent().stream().map(Product::getCode).toList());
    }

    private static String findTable(DatabaseMetaData metadata, String name) throws SQLException {
        try (var tables = metadata.getTables(null, null, "%", new String[] {"TABLE"})) {
            while (tables.next()) {
                if (tables.getString("TABLE_NAME").equalsIgnoreCase(name)) {
                    return tables.getString("TABLE_NAME");
                }
            }
        }
        return "";
    }
}
