package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.entity.AppUser;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.fixtures.M4UserFixture;
import com.minimarket.repository.AppUserRepository;
import com.minimarket.repository.ProductRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M4UserFixture users;

    @Autowired
    private M3RestFixture fixture;

    @Autowired
    private AppUserRepository appUsers;

    @Autowired
    private ProductRepository products;

    @BeforeEach
    void setUp() {
        users.load();
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        users.clear();
        fixture.clear();
    }

    @ParameterizedTest
    @CsvSource({"admin, Admin@123, ROLE_ADMIN", "staff, Staff@123, ROLE_STAFF"})
    void meReturnsLoggedInUser(String username, String password, String authority) throws Exception {
        mvc.perform(get("/api/me").with(httpBasic(username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.authorities", contains(authority)));
    }

    @ParameterizedTest
    @CsvSource({"admin, sai", "admin, ''", "ghost, Admin@123", "'', Admin@123"})
    void wrongCredentialsReturn401(String username, String password) throws Exception {
        mvc.perform(get("/api/me").with(httpBasic(username, password)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Basic ")))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.instance").value("/api/me"));
    }

    @Test
    void disabledUserReturns401() throws Exception {
        AppUser staff = appUsers.findByUsername("staff").orElseThrow();
        staff.setEnabled(false);
        appUsers.save(staff);

        mvc.perform(get("/api/me").with(httpBasic("staff", "Staff@123")))
                .andExpect(status().isUnauthorized());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "GET    | /api/products                          | 401 | 200 | 200",
            "GET    | /api/products/{productId}              | 401 | 200 | 200",
            "POST   | /api/products                          | 401 | 403 | 400",
            "PUT    | /api/products/{productId}              | 401 | 403 | 400",
            "DELETE | /api/products/{productId}              | 401 | 403 | 204",
            "GET    | /api/categories/{categoryId}/products  | 401 | 200 | 200",
            "POST   | /api/categories/{categoryId}/products  | 401 | 403 | 403",
            "POST   | /api/stock-movements                   | 401 | 400 | 400",
            "GET    | /api/orders/0                          | 401 | 404 | 404",
            "GET    | /api/reports/vat                       | 401 | 403 | 200",
            "GET    | /api/reports/low-stock                 | 401 | 403 | 200",
            "GET    | /actuator/health                       | 200 | 200 | 200",
            "GET    | /actuator/info                         | 401 | 403 | 200",
            "GET    | /api/khong-ton-tai                     | 401 | 403 | 403"
    })
    void roleMatrix(String method, String path, int anonymous, int staff, int admin) throws Exception {
        String url = path.replace("{productId}", fixture.productId("TP001").toString())
                .replace("{categoryId}", fixture.categoryId("Thực phẩm").toString());

        expectStatus(method, url, null, anonymous);
        expectStatus(method, url, httpBasic("staff", "Staff@123"), staff);
        assertThat(products.count()).isEqualTo(3);
        expectStatus(method, url, httpBasic("admin", "Admin@123"), admin);
    }

    @Test
    void preflightFromAdminFrontendIsAllowedWithoutLogin() throws Exception {
        mvc.perform(preflight("http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().string("Access-Control-Allow-Methods", containsString("PUT")))
                .andExpect(header().string("Access-Control-Allow-Headers", containsString("if-match")));
    }

    @Test
    void preflightFromUnknownOriginIsRejected() throws Exception {
        mvc.perform(preflight("http://evil.example"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"))
                .andExpect(content().string("Invalid CORS request"));
    }

    @Test
    void frontendCanReadEtag() throws Exception {
        mvc.perform(get("/api/products/{id}", fixture.productId("TP001")).with(httpBasic("staff", "Staff@123"))
                        .header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Expose-Headers", containsString("ETag")));
    }

    @Test
    void staffCanMoveStock() throws Exception {
        mvc.perform(post("/api/stock-movements").with(httpBasic("staff", "Staff@123"))
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"type":"OUT","productId":%d,"quantity":1}""".formatted(fixture.productId("DM001"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.after").value(1));
    }

    @Test
    void missingProductReturns404ProblemForStaff() throws Exception {
        Long id = fixture.productId("DM001");
        products.deleteById(id);

        mvc.perform(get("/api/products/{id}", id).with(httpBasic("staff", "Staff@123")))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Không tìm thấy hàng có id = " + id));
    }

    @Test
    void passwordIsStoredAsBcrypt() {
        assertThat(appUsers.findByUsername("admin").orElseThrow().getPassword())
                .hasSize(60)
                .startsWith("$2a$10$");
    }

    private static MockHttpServletRequestBuilder preflight(String origin) {
        return options("/api/products/1").header("Origin", origin)
                .header("Access-Control-Request-Method", "PUT")
                .header("Access-Control-Request-Headers", "authorization, content-type, if-match");
    }

    private void expectStatus(String method, String url, RequestPostProcessor credentials, int expected)
            throws Exception {
        MockHttpServletRequestBuilder request = request(HttpMethod.valueOf(method), url)
                .contentType(MediaType.APPLICATION_JSON).content("{}").header("If-Match", "*");
        MvcResult result = mvc.perform(credentials == null ? request : request.with(credentials))
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();

        assertThat(result.getResponse().getStatus()).as("%s %s", method, url).isEqualTo(expected);
        assertThat(result.getRequest().getSession(false)).isNull();
    }
}
