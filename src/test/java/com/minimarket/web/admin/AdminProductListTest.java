package com.minimarket.web.admin;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

import com.minimarket.entity.Food;
import com.minimarket.fixtures.M5UiFixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "staff", roles = "STAFF")
class AdminProductListTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M5UiFixture fixture;

    @Autowired
    private ProductRepository products;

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
    void firstPageShowsTenNumberedRowsAndMarksLowStock() throws Exception {
        mvc.perform(get("/admin/products"))
                .andExpect(status().isOk())
                .andExpect(xpath("//tbody/tr").nodeCount(10))
                .andExpect(xpath("//tbody/tr[1]/td[1]").string("1"))
                .andExpect(xpath("//tbody/tr[10]/td[1]").string("10"))
                .andExpect(xpath("//tr[td='DM001']/td[4][@class='low-stock']").string("10"))
                .andExpect(xpath("//tr[td='DM001']/td[5]").string("1.290.000 đ"))
                .andExpect(xpath("//tr[td='DM001']/td[6]").string(""))
                .andExpect(xpath("//tr[td='TP001']/td[4][@class='low-stock']").doesNotExist())
                .andExpect(xpath("//a[@class='active']").string("Sản phẩm"));
    }

    @Test
    void secondPageContinuesNumbersAndKeepsKeyword() throws Exception {
        mvc.perform(get("/admin/products").param("keyword", "tp").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(xpath("//tbody/tr[1]/td[1]").string("11"))
                .andExpect(xpath("//a[text()='Trước']/@href").string("/admin/products?keyword=tp&page=0"))
                .andExpect(xpath("//a[text()='Sau']/@href").string("/admin/products?keyword=tp&page=2"));
    }

    @Test
    void nameIsEscaped() throws Exception {
        products.save(new Food("TP900", "<b>Test</b>", 5, new BigDecimal("1000"),
                categories.findByName("Thực phẩm").orElseThrow(), null, LocalDate.parse("2027-12-01"), null));

        mvc.perform(get("/admin/products").param("keyword", "TP900"))
                .andExpect(content().string(containsString("&lt;b&gt;Test&lt;/b&gt;")))
                .andExpect(content().string(not(containsString("<b>Test</b>"))));
    }

    @Test
    void linksFollowContextPath() throws Exception {
        mvc.perform(get("/mm/admin/products").contextPath("/mm"))
                .andExpect(xpath("//link/@href").string("/mm/css/admin.css"))
                .andExpect(xpath("//form[@method='get']/@action").string("/mm/admin/products"))
                .andExpect(xpath("//a[text()='Sau']/@href").string("/mm/admin/products?keyword=&page=1"));
    }

    @Test
    void noMatchShowsMessageInsteadOfTable() throws Exception {
        mvc.perform(get("/admin/products").param("keyword", "không có"))
                .andExpect(xpath("//table").doesNotExist())
                .andExpect(content().string(containsString("Không tìm thấy sản phẩm nào.")));
    }

    @Test
    void expiryDateIsShownAsDayMonthYear() throws Exception {
        mvc.perform(get("/admin/products").param("keyword", "TP001"))
                .andExpect(xpath("//tr[td='TP001']/td[6]").string("15/01/2027"));
    }

    @Test
    void priceKeepsDecimalPart() throws Exception {
        products.save(new Food("TP900", "Kẹo lẻ", 5, new BigDecimal("1000.50"),
                categories.findByName("Thực phẩm").orElseThrow(), null, LocalDate.parse("2027-12-01"), null));

        mvc.perform(get("/admin/products").param("keyword", "TP900"))
                .andExpect(xpath("//tr[td='TP900']/td[5]").string("1.000,50 đ"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "abc", "2147483647"})
    void invalidPageReturns400(String page) throws Exception {
        mvc.perform(get("/admin/products").param("page", page))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(""));
    }

    @Test
    @WithMockUser(username = "admin", roles = "ADMIN")
    void unknownUrlAndWrongMethodUseErrorPageInsteadOfJson() throws Exception {
        mvc.perform(get("/admin")).andExpect(status().isNotFound()).andExpect(content().string(""));
        mvc.perform(get("/mm/admin/abc").contextPath("/mm"))
                .andExpect(status().isNotFound()).andExpect(content().string(""));
        mvc.perform(put("/admin/products").with(csrf()))
                .andExpect(status().isMethodNotAllowed()).andExpect(content().string(""));
    }

    @Test
    void stylesheetIsPublic() throws Exception {
        mvc.perform(get("/css/admin.css").with(anonymous())).andExpect(status().isOk());
    }
}
