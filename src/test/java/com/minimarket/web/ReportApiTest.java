package com.minimarket.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.entity.Product;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.repository.ProductRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class ReportApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M3RestFixture fixture;

    @Autowired
    private ProductRepository products;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @Test
    void vatIsTotalledByType() throws Exception {
        mvc.perform(get("/api/reports/vat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byType.FOOD").value(19200))
                .andExpect(jsonPath("$.byType.CROCKERY").value(270000))
                .andExpect(jsonPath("$.byType.ELECTRONICS").value(258000))
                .andExpect(jsonPath("$.total").value(547200));
    }

    @Test
    void vatWithoutProductsIsZeroForEveryType() throws Exception {
        products.deleteAllInBatch();

        mvc.perform(get("/api/reports/vat"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byType.length()").value(3))
                .andExpect(jsonPath("$.byType.FOOD").value(0))
                .andExpect(jsonPath("$.total").value(0));
    }

    @Test
    void lowStockReturnsOnlyProductsBelowThreshold() throws Exception {
        setQuantity("TP001", 5);

        mvc.perform(get("/api/reports/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("DM001")))
                .andExpect(jsonPath("$.content[0].quantity").value(2))
                .andExpect(jsonPath("$.page.totalElements").value(1));
    }

    @Test
    void lowStockIsSortedByQuantityAndPaged() throws Exception {
        setQuantity("TP001", 0);

        mvc.perform(get("/api/reports/low-stock?size=1"))
                .andExpect(jsonPath("$.content[*].code", contains("TP001")))
                .andExpect(jsonPath("$.page.totalElements").value(2));
        mvc.perform(get("/api/reports/low-stock?size=100"))
                .andExpect(jsonPath("$.content[*].code", contains("TP001", "DM001")))
                .andExpect(jsonPath("$.page.size").value(100));
    }

    @Test
    void lowStockWithoutMatchReturnsEmptyArray() throws Exception {
        setQuantity("DM001", 50);

        mvc.perform(get("/api/reports/low-stock"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()));
    }

    @ParameterizedTest
    @CsvSource({"20, 2", "12, 1", "2, 0", "0, 0"})
    void lowStockUsesRequestedThreshold(int threshold, int expected) throws Exception {
        mvc.perform(get("/api/reports/low-stock?threshold=" + threshold))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page.totalElements").value(expected));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "threshold=-1 | threshold phải >= 0",
            "threshold=abc | Giá trị của threshold không hợp lệ",
            "page=-1    | page phải >= 0",
            "page=abc   | Giá trị của page không hợp lệ",
            "size=0     | size phải > 0",
            "size=101   | size phải <= 100",
            "sort=abc,asc | Không hỗ trợ sắp xếp theo abc"
    })
    void invalidPageOrSortReturns400(String query, String detail) throws Exception {
        mvc.perform(get("/api/reports/low-stock?" + query))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value(detail));
    }

    private void setQuantity(String code, int quantity) {
        Product product = products.findByCode(code).orElseThrow();
        product.setQuantity(quantity);
        products.save(product);
    }
}
