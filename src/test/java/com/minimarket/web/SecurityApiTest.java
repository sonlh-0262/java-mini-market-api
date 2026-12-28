package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.entity.AppUser;
import com.minimarket.fixtures.M4UserFixture;
import com.minimarket.repository.AppUserRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M4UserFixture users;

    @Autowired
    private AppUserRepository appUsers;

    @BeforeEach
    void setUp() {
        users.load();
    }

    @AfterEach
    void tearDown() {
        users.clear();
    }

    @ParameterizedTest
    @CsvSource({"admin, Admin@123, ROLE_ADMIN", "staff, Staff@123, ROLE_STAFF"})
    void meReturnsLoggedInUser(String username, String password, String authority) throws Exception {
        mvc.perform(get("/api/me").with(httpBasic(username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.authorities", hasItem(authority)));
    }

    @ParameterizedTest
    @CsvSource({"admin, sai", "admin, ''", "ghost, Admin@123", "'', Admin@123"})
    void wrongCredentialsReturn401(String username, String password) throws Exception {
        mvc.perform(get("/api/me").with(httpBasic(username, password)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Basic ")));
    }

    @Test
    void disabledUserReturns401() throws Exception {
        AppUser staff = appUsers.findByUsername("staff").orElseThrow();
        staff.setEnabled(false);
        appUsers.save(staff);

        mvc.perform(get("/api/me").with(httpBasic("staff", "Staff@123")))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void passwordIsStoredAsBcrypt() {
        assertThat(appUsers.findByUsername("admin").orElseThrow().getPassword())
                .hasSize(60)
                .startsWith("$2a$10$");
    }
}
