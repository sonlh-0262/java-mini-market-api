package com.minimarket.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.dto.CategoryStockReport;
import com.minimarket.dto.ProductSummary;
import com.minimarket.entity.Product;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {TestDataLabConfig.class, ProductService.class})
@Transactional
class ProjectionTest {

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

    @BeforeEach
    void setUp() {
        M2Fixture.load(productRepository, categoryRepository, supplierRepository);
    }

    @Test
    void summaryProjectionReturnsOnlyRequestedFields() {
        List<ProductSummary> summaries = productRepository.findByQuantityLessThan(10);

        assertEquals(Set.of("DM001", "TP005", "DM003", "SS003"),
                summaries.stream().map(ProductSummary::getCode).collect(Collectors.toSet()));
        summaries.forEach(summary -> assertFalse(((Object) summary) instanceof Product));
        ProductSummary cooker = summaries.stream().filter(s -> s.getCode().equals("DM001")).findFirst().orElseThrow();
        assertEquals("Nồi cơm điện", cooker.getName());
        assertEquals(0, new BigDecimal("1290000").compareTo(cooker.getPrice()));
        assertEquals(2, cooker.getQuantity());
    }

    @Test
    void stockReportByCategoryMatchesGroupBySql() {
        List<CategoryStockReport> report = productRepository.stockReportByCategory();
        List<CategoryStockReport> expected = new JdbcTemplate(dataSource).query("""
                select c.name, count(*), sum(p.quantity), sum(p.price * p.quantity)
                from products p join categories c on c.id = p.category_id
                group by c.name order by c.name""",
                (rs, rowNum) -> new CategoryStockReport(rs.getString(1), rs.getLong(2), rs.getLong(3),
                        rs.getBigDecimal(4)));

        assertEquals(3, report.size());
        assertEquals(expected.size(), report.size());
        for (int i = 0; i < expected.size(); i++) {
            assertEquals(expected.get(i).categoryName(), report.get(i).categoryName());
            assertEquals(expected.get(i).productCount(), report.get(i).productCount());
            assertEquals(expected.get(i).totalQuantity(), report.get(i).totalQuantity());
            assertEquals(0, expected.get(i).stockValue().compareTo(report.get(i).stockValue()));
        }
    }

    @Test
    void stockReportHasExpectedTotalsPerCategory() {
        Map<String, CategoryStockReport> byName = productRepository.stockReportByCategory().stream()
                .collect(Collectors.toMap(CategoryStockReport::categoryName, Function.identity()));

        assertEquals(Set.of("Điện máy", "Đồ sứ", "Thực phẩm"), byName.keySet());
        assertReport(byName.get("Điện máy"), 3, 24, "13880000");
        assertReport(byName.get("Đồ sứ"), 4, 208, "9360000");
        assertReport(byName.get("Thực phẩm"), 5, 285, "3719000");
    }

    @Test
    void inventoryServicePrintsOneLinePerCategory() {
        var inventoryService = new InventoryService(productRepository, productService, product -> { }, 5);

        List<String> lines = inventoryService.stockReport();

        assertEquals(3, lines.size());
        assertTrue(lines.contains("Điện máy | 3 | 24 | 13880000.00"), lines.toString());
        assertTrue(lines.contains("Thực phẩm | 5 | 285 | 3719000.00"), lines.toString());
    }

    private static void assertReport(CategoryStockReport row, long count, long quantity, String value) {
        assertEquals(count, row.productCount());
        assertEquals(quantity, row.totalQuantity());
        assertEquals(0, new BigDecimal(value).compareTo(row.stockValue()));
    }
}
