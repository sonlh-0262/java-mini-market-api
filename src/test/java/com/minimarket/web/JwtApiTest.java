package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.minimarket.config.JwtConfig;
import com.minimarket.dto.LoginRequest;
import com.minimarket.dto.TokenResponse;
import com.minimarket.entity.AppUser;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.fixtures.M4UserFixture;
import com.minimarket.repository.AppUserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JwtApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M4UserFixture users;

    @Autowired
    private M3RestFixture fixture;

    @Autowired
    private AppUserRepository appUsers;

    @Autowired
    private JwtEncoder jwtEncoder;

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
    @CsvSource({"staff, Staff@123, STAFF", "admin, Admin@123, ADMIN"})
    void loginReturnsTokenWithRoleAndExpiry(String username, String password, String role) throws Exception {
        login(username, password)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.expiresIn").value(1800))
                .andExpect(header().doesNotExist("Set-Cookie"));

        Map<String, Object> payload = JsonPath.read(payload(token(username, password)), "$");
        assertThat(payload).containsOnlyKeys("iss", "sub", "iat", "exp", "roles")
                .containsEntry("sub", username)
                .containsEntry("roles", List.of(role));
        assertThat(((Number) payload.get("exp")).longValue() - ((Number) payload.get("iat")).longValue())
                .isEqualTo(1800);
    }

    @Test
    void staffTokenCanReadButNotDelete() throws Exception {
        String token = token("staff", "Staff@123");

        withToken(token).andExpect(status().isOk());
        mvc.perform(delete("/api/products/{id}", fixture.productId("TP001")).header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminTokenCanDelete() throws Exception {
        mvc.perform(delete("/api/products/{id}", fixture.productId("TP001"))
                        .header("Authorization", "Bearer " + token("admin", "Admin@123")))
                .andExpect(status().isNoContent());
    }

    @ParameterizedTest
    @CsvSource({"staff, sai", "ghost, Staff@123"})
    void wrongCredentialsReturn401Problem(String username, String password) throws Exception {
        assertLoginFailed(login(username, password));
    }

    @Test
    void disabledUserCannotLogin() throws Exception {
        AppUser staff = appUsers.findByUsername("staff").orElseThrow();
        staff.setEnabled(false);
        appUsers.save(staff);

        assertLoginFailed(login("staff", "Staff@123"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{\"username\":null,\"password\":\"x\"}    | username",
            "{\"username\":\"\",\"password\":\"x\"}    | username",
            "{\"username\":\"   \",\"password\":\"x\"} | username",
            "{\"username\":\"x\"}                      | password",
            "{\"username\":\"x\",\"password\":\"\"}    | password",
            "{\"username\":\"x\",\"password\":\"   \"} | password"
    })
    void blankFieldReturns400(String body, String field) throws Exception {
        login(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.length()").value(1))
                .andExpect(jsonPath("$.errors." + field).value(field + " không được để trống"));
    }

    @Test
    void changedPayloadOrSignatureIsRejected() throws Exception {
        String[] parts = token("staff", "Staff@123").split("\\.");
        String adminPayload = Base64.getUrlEncoder().withoutPadding().encodeToString(
                payload(String.join(".", parts)).replace("STAFF", "ADMIN").getBytes(StandardCharsets.UTF_8));
        char first = parts[2].charAt(0);
        String signature = (first == 'A' ? 'B' : 'A') + parts[2].substring(1);

        assertInvalidToken(parts[0] + "." + adminPayload + "." + parts[2]);
        assertInvalidToken(parts[0] + "." + parts[1] + "." + signature);
        assertInvalidToken("abc");
    }

    @Test
    void tokenIsRejectedRightAfterExpiry() throws Exception {
        Instant now = Instant.now();

        withToken(sign(jwtEncoder, JwtConfig.ISSUER, now.plusSeconds(60))).andExpect(status().isOk());
        assertInvalidToken(sign(jwtEncoder, JwtConfig.ISSUER, now.minusSeconds(1)));
    }

    @Test
    void oldTokenDoesNotBlockPublicEndpoints() throws Exception {
        String expired = "Bearer " + sign(jwtEncoder, JwtConfig.ISSUER, Instant.now().minusSeconds(1));

        mvc.perform(post("/api/auth/login").header("Authorization", expired)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"username":"staff","password":"Staff@123"}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());
        mvc.perform(get("/actuator/health").header("Authorization", expired))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource({"staff, Staff@123, ROLE_STAFF", "admin, Admin@123, ROLE_ADMIN"})
    void meReturnsSameAuthoritiesAsBasicLogin(String username, String password, String authority) throws Exception {
        mvc.perform(get("/api/me").header("Authorization", "Bearer " + token(username, password)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(username))
                .andExpect(jsonPath("$.authorities", contains(authority)));
    }

    @Test
    void tokenFromAnotherIssuerOrKeyIsRejected() throws Exception {
        JwtEncoder otherKey = NimbusJwtEncoder.withSecretKey(new SecretKeySpec(new byte[32], "HmacSHA256")).build();
        Instant expiry = Instant.now().plusSeconds(60);

        assertInvalidToken(sign(jwtEncoder, "khac", expiry));
        assertInvalidToken(sign(otherKey, JwtConfig.ISSUER, expiry));
    }

    @Test
    void passwordAndTokenAreNotPrinted() {
        assertThat(new LoginRequest("staff", "Staff@123").toString()).contains("staff").doesNotContain("Staff@123");
        assertThat(new TokenResponse("abc.def.ghi", "Bearer", 60).toString()).doesNotContain("abc.def.ghi");
    }

    private ResultActions login(String username, String password) throws Exception {
        return login("{\"username\":\"%s\",\"password\":\"%s\"}".formatted(username, password));
    }

    private ResultActions login(String body) throws Exception {
        return mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private String token(String username, String password) throws Exception {
        return JsonPath.read(login(username, password).andReturn().getResponse().getContentAsString(), "$.accessToken");
    }

    private ResultActions withToken(String token) throws Exception {
        return mvc.perform(get("/api/products").header("Authorization", "Bearer " + token));
    }

    private void assertInvalidToken(String token) throws Exception {
        withToken(token)
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", startsWith("Bearer error=\"invalid_token\"")))
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.instance").value("/api/products"));
    }

    private static void assertLoginFailed(ResultActions result) throws Exception {
        result.andExpect(status().isUnauthorized())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Sai tên đăng nhập hoặc mật khẩu"));
    }

    private static String payload(String token) {
        return new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
    }

    private static String sign(JwtEncoder encoder, String issuer, Instant expiresAt) {
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject("staff")
                .issuedAt(expiresAt.minusSeconds(60))
                .expiresAt(expiresAt)
                .claim(JwtConfig.ROLES_CLAIM, List.of("STAFF"))
                .build();
        return encoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
