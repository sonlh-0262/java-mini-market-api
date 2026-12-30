package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.config.JwtConfig;
import com.minimarket.config.SecurityConfig;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.ProblemDetailSecurityHandler;
import com.minimarket.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest({CurrentUserController.class, AuthController.class})
@ActiveProfiles("test")
@Import({AuthService.class, ErrorMessageResolver.class, JwtConfig.class, ProblemDetailSecurityHandler.class,
        SecurityConfig.class})
class LoginOutageTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @BeforeEach
    void databaseIsDown() {
        when(userDetailsService.loadUserByUsername(anyString()))
                .thenThrow(new DataAccessResourceFailureException("db down"));
    }

    @Test
    void databaseOutageIsNotReportedAsWrongPassword() throws Exception {
        mvc.perform(get("/api/me").with(httpBasic("admin", "Admin@123")))
                .andExpect(status().isInternalServerError())
                .andExpect(header().doesNotExist("WWW-Authenticate"))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Hệ thống gặp lỗi, vui lòng thử lại sau"))
                .andExpect(jsonPath("$.instance").value("/api/me"));
    }

    @Test
    void databaseOutageDuringFormLoginIsNotReportedAsWrongPassword() {
        assertThatThrownBy(() -> mvc.perform(formLogin().user("admin").password("Admin@123")))
                .isInstanceOf(AuthenticationServiceException.class);
    }

    @Test
    void databaseOutageDuringJwtLoginReturns500() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"Admin@123\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.detail").value("Hệ thống gặp lỗi, vui lòng thử lại sau"));
    }
}
