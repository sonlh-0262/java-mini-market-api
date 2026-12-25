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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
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
        mvc.perform(get("/api/categories/{id}/products?size=1000", id))
                .andExpect(jsonPath("$.content.length()").value(100));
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
