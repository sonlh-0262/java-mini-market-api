package com.minimarket.web;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.entity.Order;
import com.minimarket.fixtures.M4UserFixture;
import com.minimarket.repository.OrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OrderApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M4UserFixture users;

    @Autowired
    private OrderRepository orders;

    @BeforeEach
    void setUp() {
        users.load();
    }

    @AfterEach
    void tearDown() {
        orders.deleteAllInBatch();
        users.clear();
    }

    @ParameterizedTest
    @CsvSource({"staff, staff, Staff@123", "staff, admin, Admin@123", "admin, admin, Admin@123"})
    void ownerAndAdminCanReadOrder(String createdBy, String username, String password) throws Exception {
        Long id = orders.save(new Order(createdBy)).getId();

        read(id, username, password)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.createdBy").value(createdBy));
    }

    @Test
    void staffCannotReadOrderOfAnotherUser() throws Exception {
        Long id = orders.save(new Order("admin")).getId();

        read(id, "staff", "Staff@123")
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Bạn không có quyền thực hiện thao tác này"))
                .andExpect(jsonPath("$.createdBy").doesNotExist());
    }

    @Test
    void unknownOrderReturns404() throws Exception {
        Long id = orders.save(new Order("staff")).getId();
        orders.deleteById(id);

        read(id, "staff", "Staff@123")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Không tìm thấy đơn hàng " + id));
    }

    private ResultActions read(Long id, String username, String password) throws Exception {
        return mvc.perform(get("/api/orders/{id}", id).with(httpBasic(username, password)));
    }
}
