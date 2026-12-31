package com.minimarket.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.minimarket.fixtures.M5UiFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(properties = "minimarket.stock.highlight-threshold=50")
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "STAFF")
class StockHighlightTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M5UiFixture fixture;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @Test
    void listMarksStockBelowConfiguredThreshold() throws Exception {
        HtmlPage list = HtmlPage.of(mvc.perform(get("/admin/products").param("keyword", "TP")));

        assertThat(list.count("//tr[td='TP101']/td[@class='low-stock']")).isEqualTo(1);
        assertThat(list.count("//tr[td='TP001']/td[@class='low-stock']")).isZero();
    }
}
