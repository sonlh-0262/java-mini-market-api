package com.minimarket.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.fixtures.M4UserFixture;
import com.minimarket.fixtures.M5UiFixture;
import com.minimarket.repository.ProductRepository;
import com.minimarket.service.InventoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminProductRoleTest {

    private static final String LOGOUT_TOKEN = "//form[@action='/logout']/input[@name='_csrf']/@value";
    private static final String DELETE_FORM = "//form[contains(@action, '/delete')]";
    private static final String FLASH = "//p[@class='flash']";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M5UiFixture fixture;

    @Autowired
    private M4UserFixture users;

    @Autowired
    private InventoryService inventoryService;

    @MockitoSpyBean
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        fixture.load();
        users.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
        users.clear();
    }

    @Test
    void staffSeesNameButNoWriteControlsAndCannotDelete() throws Exception {
        MockHttpSession session = login("staff", "Staff@123");
        HtmlPage list = list(session);

        assertThat(list.text("//form[@action='/logout']/span")).isEqualTo("staff");
        assertThat(list.count(DELETE_FORM)).isZero();

        submitDelete(session, "TP101", list.text(LOGOUT_TOKEN), 403);
        assertThat(fixture.productCount()).isEqualTo(25);
    }

    @Test
    void adminDeletesOnlyWithCsrfToken() throws Exception {
        MockHttpSession session = login("admin", "Admin@123");
        HtmlPage list = list(session);

        assertThat(list.text("//form[@action='/logout']/span")).isEqualTo("admin");
        assertThat(list.count(DELETE_FORM)).isEqualTo(10);
        assertThat(list.count(DELETE_FORM + "/input[@name='_csrf']")).isEqualTo(10);

        submitDelete(session, "TP101", "", 403);
        assertThat(fixture.productCount()).isEqualTo(25);

        submitDelete(session, "TP101", list.text(DELETE_FORM + "/input[@name='_csrf']/@value"), 302);
        assertThat(fixture.productCount()).isEqualTo(24);
    }

    @Test
    void productWithMovementIsKeptAndReported() throws Exception {
        MockHttpSession session = login("admin", "Admin@123");
        Long id = fixture.product("DM001").getId();
        inventoryService.stockOut(id, 1, "staff");

        mvc.perform(post("/admin/products/{id}/delete", id).session(session)
                        .param("_csrf", list(session).text(LOGOUT_TOKEN)))
                .andExpect(redirectedUrl("/admin/products"));

        assertThat(list(session).text(FLASH)).isEqualTo("Không xóa được sản phẩm đã có phiếu kho hoặc đơn hàng");
        assertThat(fixture.productCount()).isEqualTo(25);
    }

    @Test
    void lockFailureOnDeleteAsksToRetry() throws Exception {
        MockHttpSession session = login("admin", "Admin@123");
        Long id = fixture.product("DM001").getId();
        doThrow(new CannotAcquireLockException("lock")).when(productRepository).removeById(id);

        submitDelete(session, "DM001", list(session).text(LOGOUT_TOKEN), 302);

        assertThat(list(session).text(FLASH)).isEqualTo("Sản phẩm đang được giao dịch khác cập nhật, vui lòng thử lại");
        assertThat(fixture.productCount()).isEqualTo(25);
    }

    @Test
    void deletingUnknownProductReturns404() throws Exception {
        MockHttpSession session = login("admin", "Admin@123");

        mvc.perform(post("/admin/products/0/delete").session(session)
                        .param("_csrf", list(session).text(LOGOUT_TOKEN)))
                .andExpect(status().isNotFound());
    }

    @Test
    void logoutEndsSession() throws Exception {
        MockHttpSession session = login("staff", "Staff@123");

        mvc.perform(post("/logout").session(session).param("_csrf", list(session).text(LOGOUT_TOKEN)))
                .andExpect(redirectedUrl("/login?logout"));

        assertThat(session.isInvalid()).isTrue();
        mvc.perform(get("/admin/products")).andExpect(redirectedUrl("/login"));
    }

    @Test
    void apiKeepsItsOwnStatusCodes() throws Exception {
        String url = "/api/products/" + fixture.product("TP101").getId();

        mvc.perform(get(url)).andExpect(status().isUnauthorized());
        mvc.perform(get(url).with(httpBasic("staff", "Staff@123"))).andExpect(status().isOk());
        mvc.perform(delete(url).with(httpBasic("staff", "Staff@123"))).andExpect(status().isForbidden());
    }

    private MockHttpSession login(String username, String password) throws Exception {
        return (MockHttpSession) mvc.perform(formLogin().user(username).password(password))
                .andExpect(redirectedUrl("/admin/products"))
                .andReturn().getRequest().getSession();
    }

    private HtmlPage list(MockHttpSession session) throws Exception {
        return HtmlPage.of(mvc.perform(get("/admin/products").session(session)).andExpect(status().isOk()));
    }

    private void submitDelete(MockHttpSession session, String code, String token, int expected) throws Exception {
        mvc.perform(post("/admin/products/{id}/delete", fixture.product(code).getId()).session(session)
                        .param("_csrf", token))
                .andExpect(status().is(expected));
    }
}
