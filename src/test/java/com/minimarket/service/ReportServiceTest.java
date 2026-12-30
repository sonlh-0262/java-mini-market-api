package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.minimarket.dto.ProductResponse;
import com.minimarket.entity.Category;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Product;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest(properties = {"minimarket.stock.low-threshold=20", "minimarket.vat.food=0.08"})
@ActiveProfiles("test")
class ReportServiceTest {

    @Autowired
    private ReportService reportService;

    @Autowired
    private InventoryReportService inventoryReportService;

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository products;

    @Autowired
    private M3RestFixture fixture;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @Test
    void lowStockUsesConfiguredThreshold() {
        assertThat(inventoryReportService.lowStock(null, PageRequest.of(0, 20, Sort.by("quantity"))))
                .extracting(ProductResponse::code)
                .containsExactly("DM001", "TP001");
    }

    @Test
    void configuredVatRateAppliesToReportAndProduct() {
        BigDecimal vat = reportService.vatOf(products.findByCode("TP001").orElseThrow());

        assertThat(vat).isEqualByComparingTo("30720");
        assertThat(productService.findById(fixture.productId("TP001")).vatRate()).isEqualByComparingTo("0.08");
    }

    @ParameterizedTest
    @CsvSource({"32505, 3251", "32504, 3250"})
    void vatIsRoundedHalfUpPerLine(BigDecimal price, BigDecimal expected) {
        Product cooker = new Electronics("DM001", "Nồi cơm điện", 1, price, new Category("Điện máy"), 12, 0.7);

        assertThat(reportService.vatOf(cooker)).isEqualTo(expected);
    }

    @Test
    void eachTypeUsesItsOwnRate() {
        assertThat(reportService.vatOf(products.findByCode("SS001").orElseThrow())).isEqualByComparingTo("270000");
        assertThat(reportService.vatOf(products.findByCode("DM001").orElseThrow())).isEqualByComparingTo("258000");
    }
}
