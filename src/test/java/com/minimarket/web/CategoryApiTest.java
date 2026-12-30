package com.minimarket.web;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.entity.Category;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.repository.CategoryRepository;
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
class CategoryApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M3RestFixture fixture;

    @Autowired
    private CategoryRepository categories;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @Test
    void returnsOnlyProductsOfCategory() throws Exception {
        mvc.perform(get("/api/categories/{id}/products", fixture.categoryId("Đồ sứ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("SS001")));
    }

    @Test
    void productsArePagedInCodeOrder() throws Exception {
        fixture.loadSamples(101);
        Long id = fixture.categoryId("Thực phẩm");

        mvc.perform(get("/api/categories/{id}/products?page=1&size=2", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].code", contains("TP102", "TP103")))
                .andExpect(jsonPath("$.page.totalElements").value(102));
        mvc.perform(get("/api/categories/{id}/products?size=100", id))
                .andExpect(jsonPath("$.content.length()").value(100));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "page=-1    | page phải >= 0",
            "page=abc   | Giá trị của page không hợp lệ",
            "size=0     | size phải > 0",
            "size=101   | size phải <= 100",
            "size=abc   | Giá trị của size không hợp lệ",
            "sort=abc,asc | Không hỗ trợ sắp xếp theo abc"
    })
    void invalidSortOrPageReturns400(String query, String detail) throws Exception {
        mvc.perform(get("/api/categories/{id}/products?" + query, fixture.categoryId("Đồ sứ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value(detail));
    }

    @Test
    void categoryWithoutProductsReturnsEmptyArray() throws Exception {
        Long id = categories.save(new Category("Đồ uống")).getId();

        mvc.perform(get("/api/categories/{id}/products", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", empty()));
    }

    @Test
    void unknownCategoryReturns404() throws Exception {
        Long id = categories.save(new Category("Đồ uống")).getId();
        categories.deleteById(id);

        mvc.perform(get("/api/categories/{id}/products", id))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
