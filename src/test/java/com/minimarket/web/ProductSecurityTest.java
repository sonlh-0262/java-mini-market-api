package com.minimarket.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.fixtures.M3RestFixture;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProductSecurityTest {

    @Autowired
    private MockMvc mvc;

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

    @ParameterizedTest
    @CsvSource({"GET, /api/products", "DELETE, /api/products/{id}", "GET, /api/reports/vat",
            "POST, /api/stock-movements"})
    void anonymousGets401Problem(String method, String url) throws Exception {
        assertProblem(mvc.perform(build(method, url)), 401, url, "Cần đăng nhập, hoặc thông tin đăng nhập không hợp lệ");
    }

    @ParameterizedTest
    @CsvSource({"GET, /api/products, 200", "DELETE, /api/products/{id}, 403", "GET, /api/reports/vat, 403",
            "POST, /api/stock-movements, 200"})
    @WithMockUser(roles = "STAFF")
    void staffFollowsMatrix(String method, String url, int expected) throws Exception {
        assertStaff(mvc.perform(build(method, url)), expected, url);
    }

    @ParameterizedTest
    @CsvSource({"GET, /api/products, 200", "DELETE, /api/products/{id}, 204", "GET, /api/reports/vat, 200",
            "POST, /api/stock-movements, 200"})
    @WithMockUser(roles = "ADMIN")
    void adminFollowsMatrix(String method, String url, int expected) throws Exception {
        mvc.perform(build(method, url)).andExpect(status().is(expected));
    }

    @ParameterizedTest
    @CsvSource({"GET, /api/products, 200, 200", "DELETE, /api/products/{id}, 403, 204",
            "GET, /api/reports/vat, 403, 200", "POST, /api/stock-movements, 200, 200"})
    void jwtFollowsMatrix(String method, String url, int staff, int admin) throws Exception {
        assertStaff(mvc.perform(build(method, url).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_STAFF")))),
                staff, url);
        mvc.perform(build(method, url).with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().is(admin));
    }

    private MockHttpServletRequestBuilder build(String method, String url) {
        return request(HttpMethod.valueOf(method), path(url)).contentType(MediaType.APPLICATION_JSON).content("""
                {"type":"IN","productId":%d,"quantity":1}""".formatted(fixture.productId("TP001")));
    }

    private String path(String url) {
        return url.replace("{id}", fixture.productId("TP001").toString());
    }

    private void assertStaff(ResultActions result, int expected, String url) throws Exception {
        if (expected == 403) {
            assertProblem(result, 403, url, "Bạn không có quyền thực hiện thao tác này");
        } else {
            result.andExpect(status().is(expected));
        }
    }

    private void assertProblem(ResultActions result, int status, String url, String detail) throws Exception {
        result.andExpect(status().is(status))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.instance").value(path(url)))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
