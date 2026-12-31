package com.minimarket.web.admin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.fixtures.M4UserFixture;
import com.minimarket.fixtures.M5UiFixture;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "admin", roles = "ADMIN")
class AdminLanguageTest {

    private static final String LIST = "/admin/products";

    private MockHttpSession session = new MockHttpSession();
    private Cookie language = new Cookie("other", "1");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M5UiFixture fixture;

    @Autowired
    private M4UserFixture users;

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
    void englishStaysUntilVietnameseIsChosen() throws Exception {
        assertThat(open(get(LIST).param("lang", "en")).text("//h1")).isEqualTo("Product list");

        HtmlPage list = open(get(LIST));
        assertThat(list.text("//html/@lang")).isEqualTo("en");
        assertThat(list.text("//th[3]")).isEqualTo("Product name");
        assertThat(list.text("//tr[td='DM001']/td[5]")).isEqualTo("1.290.000 đ");
        assertThat(list.text("//tr[td='TP001']/td[6]")).isEqualTo("15/01/2027");

        HtmlPage form = open(post(LIST).with(csrf()).param("name", " "));
        assertThat(form.text("//div[input/@name='name']/span")).isEqualTo("Product name must not be blank");

        assertThat(open(get(LIST).param("lang", "vi")).text("//h1")).isEqualTo("Danh sách sản phẩm");
        assertThat(open(get(LIST)).text("//h1")).isEqualTo("Danh sách sản phẩm");
    }

    @Test
    void languageOutlivesSession() throws Exception {
        open(get(LIST).param("lang", "en"));
        session = new MockHttpSession();

        assertThat(language.getMaxAge()).isEqualTo(365 * 24 * 60 * 60);
        assertThat(open(get("/login")).text("//h1")).isEqualTo("Log in");
        assertThat(open(get(LIST)).text("//h1")).isEqualTo("Product list");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "@@", "vi_!!"})
    void damagedLanguageCookieIsIgnored(String value) throws Exception {
        language = new Cookie("lang", value);

        assertThat(open(get(LIST)).text("//h1")).isEqualTo("Danh sách sản phẩm");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "fr", "@@"})
    void unsupportedLanguageShowsVietnamese(String lang) throws Exception {
        HtmlPage list = open(get(LIST).param("lang", lang).header("Accept-Language", "en"));

        assertThat(list.text("//html/@lang")).isEqualTo("vi");
        assertThat(list.text("//h1")).isEqualTo("Danh sách sản phẩm");
    }

    @Test
    void languageLinkKeepsSearchAndPage() throws Exception {
        String english = "//nav[@class='navbar']//a[text()='EN']/@href";

        assertThat(open(get(LIST).param("keyword", "TP").param("page", "1")).text(english))
                .isEqualTo("/admin/products?keyword=TP&page=1&lang=en");
        assertThat(open(get(LIST + "/new")).text(english)).isEqualTo("?lang=en");
        assertThat(open(get("/login")).text(english)).isEqualTo("?lang=en");
    }

    @Test
    void apiIgnoresLanguageOfAdminPages() throws Exception {
        open(get(LIST).param("lang", "en"));

        mvc.perform(get("/api/products").param("page", "-1").cookie(language).header("Accept-Language", "vi")
                        .with(httpBasic("staff", "Staff@123")))
                .andExpect(jsonPath("$.detail").value("page phải >= 0"));
    }

    @Test
    void apiFollowsHeaderAndCreatesNoSession() throws Exception {
        var response = mvc.perform(get("/api/products").param("lang", "en").with(httpBasic("staff", "Staff@123")))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(response.getRequest().getSession(false)).isNull();

        mvc.perform(get("/api/products").param("page", "-1").with(httpBasic("staff", "Staff@123")))
                .andExpect(jsonPath("$.detail").value("page phải >= 0"));
        mvc.perform(get("/api/products").param("page", "-1").header("Accept-Language", "en")
                        .with(httpBasic("staff", "Staff@123")))
                .andExpect(jsonPath("$.detail").value("page must be >= 0"));
    }

    @Test
    void apiSecurityErrorsFollowHeaderNotServerLanguage() throws Exception {
        mvc.perform(get("/api/products").with(httpBasic("staff", "sai")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Cần đăng nhập, hoặc thông tin đăng nhập không hợp lệ"));
        mvc.perform(get("/api/products").with(httpBasic("staff", "sai")).header("Accept-Language", "en"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Authentication is required, or the credentials are not valid"));
    }

    private HtmlPage open(MockHttpServletRequestBuilder request) throws Exception {
        ResultActions result = mvc.perform(request.session(session).cookie(language)).andExpect(status().isOk());
        Cookie changed = result.andReturn().getResponse().getCookie("lang");
        if (changed != null) {
            language = changed;
        }
        return HtmlPage.of(result);
    }
}
