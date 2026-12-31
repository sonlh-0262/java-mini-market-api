package com.minimarket.config;

import com.minimarket.entity.Role;
import com.minimarket.exception.ProblemDetailSecurityHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.security.access.hierarchicalroles.RoleHierarchy;
import org.springframework.security.access.hierarchicalroles.RoleHierarchyImpl;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.ObjectPostProcessor;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.access.AccessDeniedHandlerImpl;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private static final String ADMIN = Role.ADMIN.name();
    private static final String STAFF = Role.STAFF.name();
    private static final RequestMatcher PUBLIC = new OrRequestMatcher(
            PathPatternRequestMatcher.withDefaults().matcher("/error"),
            PathPatternRequestMatcher.withDefaults().matcher("/actuator/health"),
            PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/login"));

    @Bean
    @Order(1)
    public SecurityFilterChain adminSecurity(HttpSecurity http) throws Exception {
        return http
                .securityMatcher("/admin/**", "/login", "/logout", "/access-denied", "/css/**")
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/login", "/logout", "/access-denied").permitAll()
                        .requestMatchers(HttpMethod.GET, "/css/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/admin/products").hasRole(STAFF)
                        .requestMatchers("/admin/**").hasRole(ADMIN)
                        .anyRequest().denyAll())
                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/admin/products")
                        .withObjectPostProcessor(rethrowServiceErrors()))
                .exceptionHandling(errors -> errors.accessDeniedHandler(loginWhenSessionIsGone()))
                .build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain apiSecurity(HttpSecurity http, ProblemDetailSecurityHandler problemHandler)
            throws Exception {
        return stateless(http.securityMatcher("/api/**"), problemHandler)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC).permitAll()
                        .requestMatchers("/api/me").authenticated()
                        .requestMatchers(HttpMethod.GET, "/api/products/**", "/api/categories/**").hasRole(STAFF)
                        .requestMatchers("/api/products/**").hasRole(ADMIN)
                        .requestMatchers("/api/stock-movements/**", "/api/orders/**").hasRole(STAFF)
                        .requestMatchers("/api/reports/**").hasRole(ADMIN)
                        .anyRequest().denyAll())
                .build();
    }

    @Bean
    @Order(3)
    public SecurityFilterChain defaultSecurity(HttpSecurity http, ProblemDetailSecurityHandler problemHandler)
            throws Exception {
        return stateless(http, problemHandler)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(PUBLIC).permitAll()
                        .requestMatchers("/actuator/**").hasRole(ADMIN)
                        .anyRequest().denyAll())
                .build();
    }

    private static HttpSecurity stateless(HttpSecurity http, ProblemDetailSecurityHandler problemHandler)
            throws Exception {
        DefaultBearerTokenResolver bearerToken = new DefaultBearerTokenResolver();
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(basic -> basic.authenticationEntryPoint(problemHandler))
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenResolver(request ->
                                PUBLIC.matches(request) ? null : bearerToken.resolve(request))
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler))
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint(problemHandler)
                        .accessDeniedHandler(problemHandler));
    }

    private static AccessDeniedHandler loginWhenSessionIsGone() {
        AccessDeniedHandlerImpl showDenied = new AccessDeniedHandlerImpl();
        showDenied.setErrorPage("/access-denied");
        return (request, response, ex) -> {
            if (SecurityContextHolder.getContext().getAuthentication() == null) {
                response.sendRedirect(request.getContextPath() + "/login?expired");
                return;
            }
            showDenied.handle(request, response, ex);
        };
    }

    private static ObjectPostProcessor<UsernamePasswordAuthenticationFilter> rethrowServiceErrors() {
        AuthenticationFailureHandler showError = new SimpleUrlAuthenticationFailureHandler("/login?error");
        return new ObjectPostProcessor<>() {
            @Override
            public <F extends UsernamePasswordAuthenticationFilter> F postProcess(F filter) {
                filter.setAuthenticationFailureHandler((request, response, ex) -> {
                    if (ex instanceof AuthenticationServiceException) {
                        throw ex;
                    }
                    showError.onAuthenticationFailure(request, response, ex);
                });
                return filter;
            }
        };
    }

    @Bean
    public static RoleHierarchy roleHierarchy() {
        return RoleHierarchyImpl.withDefaultRolePrefix().role(ADMIN).implies(STAFF).build();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration config) throws Exception {
        return config.getAuthenticationManager();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
