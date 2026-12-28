package com.minimarket.web;

import static org.hamcrest.Matchers.matchesPattern;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.fixtures.DevDataSeeder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"dev", "test"})
@WithMockUser(roles = "ADMIN")
class ActuatorDevTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private DevDataSeeder devDataSeeder;

    @Test
    void healthIsUpWithDatabaseDetails() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components.db.status").value("UP"));
    }

    @Test
    void infoReturnsNameAndVersion() throws Exception {
        mvc.perform(get("/actuator/info"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.app.name").value("mini-market-api"))
                .andExpect(jsonPath("$.app.version").value(matchesPattern("\\d+\\.\\d+\\.\\d+.*")));
    }

    @Test
    void envMasksPassword() throws Exception {
        mvc.perform(get("/actuator/env/spring.datasource.password"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.property.value").value("******"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"beans", "conditions", "mappings"})
    void internalEndpointsAreNotExposed(String endpoint) throws Exception {
        mvc.perform(get("/actuator/{endpoint}", endpoint))
                .andExpect(status().isNotFound());
    }
}
