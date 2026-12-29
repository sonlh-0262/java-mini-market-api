package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.service.InventoryService;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class ConcurrentUpdateApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private InventoryService inventoryService;

    @MockitoSpyBean
    private CategoryRepository categories;

    @BeforeEach
    void setUp() {
        stock.load();
    }

    @AfterEach
    void tearDown() {
        stock.clear();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "vi | Dữ liệu vừa được cập nhật | Dữ liệu vừa được giao dịch khác cập nhật, vui lòng thử lại",
            "en | Concurrent update | The data was just updated by another transaction, please try again"
    })
    void stockChangedDuringUpdateReturns409(String language, String title, String detail) throws Exception {
        Long id = stock.productId("DM001");
        MockHttpServletResponse current = mvc.perform(get("/api/products/{id}", id)).andReturn().getResponse();
        String body = current.getContentAsString().replace("\"quantity\":10", "\"quantity\":9");
        doAnswer(call -> {
            CompletableFuture.runAsync(() -> inventoryService.stockOut(id, 6, "staff")).get(10, TimeUnit.SECONDS);
            return categories.findByName("Điện máy");
        }).when(categories).findById(anyLong());

        mvc.perform(put("/api/products/{id}", id).header("If-Match", current.getHeader("ETag"))
                        .header("Accept-Language", language)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value(title))
                .andExpect(jsonPath("$.detail").value(detail));

        assertThat(stock.quantity("DM001")).isEqualTo(4);
    }
}
