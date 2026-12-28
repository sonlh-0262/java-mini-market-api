package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.minimarket.config.SecurityConfig;
import com.minimarket.exception.ErrorMessageResolver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(CurrentUserController.class)
@ActiveProfiles("test")
@Import({ErrorMessageResolver.class, SecurityConfig.class})
class LoginOutageTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private UserDetailsService userDetailsService;

    @Test
    void databaseOutageIsNotReportedAsWrongPassword() {
        when(userDetailsService.loadUserByUsername(anyString()))
                .thenThrow(new DataAccessResourceFailureException("db down"));

        assertThatThrownBy(() -> mvc.perform(get("/api/me").with(httpBasic("admin", "Admin@123"))))
                .isInstanceOf(AuthenticationServiceException.class)
                .hasRootCauseInstanceOf(DataAccessResourceFailureException.class);
    }
}
