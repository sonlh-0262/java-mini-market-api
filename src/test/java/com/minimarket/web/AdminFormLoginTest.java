package com.minimarket.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.xpath;

import com.minimarket.fixtures.M4UserFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminFormLoginTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M4UserFixture users;

    @BeforeEach
    void setUp() {
        users.load();
    }

    @AfterEach
    void tearDown() {
        users.clear();
    }

    @Test
    void adminPageRedirectsToFormWithCsrfToken() throws Exception {
        mvc.perform(get("/admin/products").accept(MediaType.TEXT_HTML))
                .andExpect(status().isFound())
                .andExpect(redirectedUrl("/login"));
        mvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(xpath("//main/form[@action='/login']/input[@name='_csrf']").exists())
                .andExpect(xpath("//input[@name='username']").exists())
                .andExpect(xpath("//input[@name='password'][@type='password']").exists())
                .andExpect(xpath("//main/p").doesNotExist());
    }

    @Test
    void apiNeverRedirectsToLoginForm() throws Exception {
        mvc.perform(get("/api/products").accept(MediaType.TEXT_HTML))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Location"))
                .andExpect(header().doesNotExist("Set-Cookie"));
    }

    @Test
    void formSessionOpensAdminButNotApi() throws Exception {
        MockHttpSession session = (MockHttpSession) mvc.perform(formLogin().user("staff").password("Staff@123"))
                .andExpect(redirectedUrl("/admin/products"))
                .andReturn().getRequest().getSession();

        mvc.perform(get("/admin/products").session(session)).andExpect(status().isOk());
        mvc.perform(get("/api/products").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    void wrongPasswordShowsErrorOnForm() throws Exception {
        mvc.perform(formLogin().user("staff").password("sai")).andExpect(redirectedUrl("/login?error"));
        mvc.perform(get("/login?error"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Sai tên đăng nhập hoặc mật khẩu.")));
    }

    @Test
    void logoutShowsMessageOnForm() throws Exception {
        mvc.perform(get("/login?logout"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Bạn đã đăng xuất.")));
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void openingLogoutUrlReturnsToList() throws Exception {
        mvc.perform(get("/logout")).andExpect(redirectedUrl("/admin/products"));
    }

    @Test
    void loginWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/login").param("username", "admin").param("password", "Admin@123"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminWriteNeedsCsrfToken() throws Exception {
        mvc.perform(post("/admin/products")).andExpect(status().isForbidden());
        mvc.perform(post("/admin/products").with(csrf())).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void staffCannotWriteAdminPages() throws Exception {
        mvc.perform(post("/admin/products").with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(forwardedUrl("/access-denied"));
    }

    @Test
    @WithMockUser(roles = "STAFF")
    void accessDeniedPageAnswersForwardedPost() throws Exception {
        mvc.perform(post("/access-denied").with(csrf()))
                .andExpect(status().isForbidden())
                .andExpect(xpath("//nav[@class='navbar']").exists())
                .andExpect(content().string(containsString("Bạn không có quyền thực hiện thao tác này")));
    }
}
