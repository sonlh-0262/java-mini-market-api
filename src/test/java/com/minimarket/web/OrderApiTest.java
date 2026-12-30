package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.entity.AuditLog;
import com.minimarket.entity.Order;
import com.minimarket.entity.StockMovement;
import com.minimarket.entity.StockMovementType;
import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.fixtures.M4UserFixture;
import com.minimarket.repository.AuditLogRepository;
import com.minimarket.repository.OrderRepository;
import com.minimarket.repository.StockMovementRepository;
import jakarta.persistence.EntityManagerFactory;
import java.time.Instant;
import java.util.Collections;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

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

    @Autowired
    private StockMovementRepository movements;

    @Autowired
    private AuditLogRepository auditLogs;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private EntityManagerFactory emf;

    @BeforeEach
    void setUp() {
        users.load();
        stock.load();
    }

    @AfterEach
    void tearDown() {
        stock.clear();
        users.clear();
    }

    @Test
    void orderReducesStockAndCanBeReadBack() throws Exception {
        MockHttpServletResponse created = place("""
                {"items":[{"productCode":"TP001","quantity":5},{"productCode":" dm001 ","quantity":2}]}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.createdBy").value("staff"))
                .andExpect(jsonPath("$.items[*].productCode", contains("DM001", "TP001")))
                .andExpect(jsonPath("$.items[*].quantity", contains(2, 5)))
                .andExpect(jsonPath("$.items[0].price").value(1290000.0))
                .andExpect(jsonPath("$.items[0].amount").value(2580000.0))
                .andExpect(jsonPath("$.items[*].vat", contains(258000, 8000)))
                .andExpect(jsonPath("$.vat").value(266000))
                .andExpect(jsonPath("$.total").value(3006000.0))
                .andReturn().getResponse();

        assertStock(45, 8);
        Statistics statistics = emf.unwrap(SessionFactory.class).getStatistics();
        mvc.perform(get(created.getHeader("Location")).with(user("staff").roles("STAFF")))
                .andExpect(status().isOk())
                .andExpect(content().json(created.getContentAsString(), JsonCompareMode.STRICT));
        statistics.clear();
        mvc.perform(get(created.getHeader("Location")).with(user("staff").roles("STAFF")));
        assertThat(statistics.getPrepareStatementCount()).isEqualTo(1);
    }

    @Test
    void eachItemCreatesOutMovement() throws Exception {
        place("""
                {"items":[{"productCode":"TP001","quantity":5},{"productCode":"DM001","quantity":2}]}""")
                .andExpect(status().isCreated());

        assertThat(movements.findAll())
                .extracting(StockMovement::getType, m -> m.getProduct().getId(), StockMovement::getQuantity,
                        StockMovement::getCreatedBy)
                .containsExactlyInAnyOrder(
                        tuple(StockMovementType.OUT, stock.productId("DM001"), 2, "staff"),
                        tuple(StockMovementType.OUT, stock.productId("TP001"), 5, "staff"));
    }

    @Test
    void insufficientStockCancelsWholeOrder() throws Exception {
        place("""
                {"items":[{"productCode":"TP001","quantity":5},{"productCode":"DM001","quantity":20}]}""")
                .andExpect(status().isConflict())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Không đủ tồn kho DM001: còn 10, yêu cầu 20"));

        assertNothingChanged();
    }

    @Test
    void failureOfLastItemRestoresEarlierItems() throws Exception {
        place("""
                {"items":[{"productCode":"DM001","quantity":2},{"productCode":"TP001","quantity":51}]}""")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.productCode").value("TP001"));

        assertNothingChanged();
    }

    @Test
    void unknownProductCancelsWholeOrder() throws Exception {
        MockHttpServletRequestBuilder order = order("""
                {"items":[{"productCode":"DM001","quantity":2},{"productCode":"TP999","quantity":1}]}""");

        mvc.perform(order)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/product-not-found"))
                .andExpect(jsonPath("$.title").value("Không tìm thấy sản phẩm"))
                .andExpect(jsonPath("$.detail").value("Không tìm thấy sản phẩm TP999"));
        mvc.perform(order.header("Accept-Language", "en"))
                .andExpect(jsonPath("$.title").value("Product Not Found"))
                .andExpect(jsonPath("$.detail").value("Product TP999 was not found"));

        assertNothingChanged();
    }

    @Test
    void repeatedProductIsMergedIntoOneItem() throws Exception {
        place("""
                {"items":[{"productCode":"DM001","quantity":6},{"productCode":" dm001 ","quantity":4}]}""")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.items[*].productCode", contains("DM001")))
                .andExpect(jsonPath("$.items[*].quantity", contains(10)))
                .andExpect(jsonPath("$.vat").value(1290000))
                .andExpect(jsonPath("$.total").value(14190000.0));

        assertThat(movements.findAll()).extracting(StockMovement::getQuantity).containsExactly(10);
        assertStock(50, 0);
    }

    @ParameterizedTest
    @CsvSource({"6, 4, 1, 11", "2147483647, 2147483647, 3, 4294967297"})
    void repeatedProductIsCheckedByTotalQuantity(int first, int second, int third, long total) throws Exception {
        place("""
                {"items":[{"productCode":"DM001","quantity":%d},{"productCode":"DM001","quantity":%d},
                          {"productCode":"DM001","quantity":%d}]}""".formatted(first, second, third))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.requested").value(total))
                .andExpect(jsonPath("$.available").value(10))
                .andExpect(jsonPath("$.detail").value("Không đủ tồn kho DM001: còn 10, yêu cầu " + total));

        assertThat(auditLogs.findAll()).extracting(AuditLog::getDetail)
                .containsExactly("staff: Không đủ tồn kho DM001: còn 10, yêu cầu " + total);
        assertNothingChanged();
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "{}                                                | items                | items không được để trống",
            "{\"items\":null}                                  | items                | items không được để trống",
            "{\"items\":[]}                                    | items                | items không được để trống",
            "{\"items\":[null]}                                | items[0]             | items[0] không được để trống",
            "{\"items\":[{\"quantity\":1}]}                    | items[0].productCode | items[0].productCode không được để trống",
            "{\"items\":[{\"productCode\":\"\",\"quantity\":1}]} | items[0].productCode | Mã hàng gồm TP, SS hoặc DM và 3 chữ số, ví dụ TP001",
            "{\"items\":[{\"productCode\":\"   \",\"quantity\":1}]} | items[0].productCode | Mã hàng gồm TP, SS hoặc DM và 3 chữ số, ví dụ TP001",
            "{\"items\":[{\"productCode\":\"F01\",\"quantity\":1}]} | items[0].productCode | Mã hàng gồm TP, SS hoặc DM và 3 chữ số, ví dụ TP001",
            "{\"items\":[{\"productCode\":\"TP001\"}]}         | items[0].quantity    | items[0].quantity không được để trống",
            "{\"items\":[{\"productCode\":\"TP001\",\"quantity\":0}]} | items[0].quantity | items[0].quantity phải > 0"
    })
    void invalidOrderReturns400(String body, String field, String message) throws Exception {
        place(body)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(message))
                .andExpect(jsonPath("$.errors['" + field + "']").value(message));

        assertNothingChanged();
    }

    @Test
    void orderHasAtMost100Items() throws Exception {
        String item = "{\"productCode\":\"TP001\",\"quantity\":1}";

        place("{\"items\":[" + String.join(",", Collections.nCopies(101, item)) + "]}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("items có tối đa 100 dòng"));

        assertNothingChanged();
    }

    @Test
    void unsupportedAcceptIsRejectedBeforeOrdering() throws Exception {
        mvc.perform(order("""
                        {"items":[{"productCode":"TP001","quantity":5}]}""").accept(MediaType.APPLICATION_XML))
                .andExpect(status().isNotAcceptable());

        assertNothingChanged();
    }

    @Test
    void orderedProductCannotBeDeleted() throws Exception {
        place("""
                {"items":[{"productCode":"TP001","quantity":5}]}""");

        mvc.perform(delete("/api/products/{id}", stock.productId("TP001")).with(user("admin").roles("ADMIN")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(
                        "Dữ liệu đang được dùng ở nơi khác hoặc dữ liệu liên quan không còn tồn tại"));
    }

    @ParameterizedTest
    @CsvSource({"staff, staff, Staff@123", "staff, admin, Admin@123", "admin, admin, Admin@123"})
    void ownerAndAdminCanReadOrder(String createdBy, String username, String password) throws Exception {
        Long id = orders.save(new Order(createdBy, Instant.now())).getId();

        read(id, username, password)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.createdBy").value(createdBy));
    }

    @Test
    void staffCannotReadOrderOfAnotherUser() throws Exception {
        Long id = orders.save(new Order("admin", Instant.now())).getId();

        read(id, "staff", "Staff@123")
                .andExpect(status().isForbidden())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Bạn không có quyền thực hiện thao tác này"))
                .andExpect(jsonPath("$.createdBy").doesNotExist());
    }

    @Test
    void unknownOrderReturns404() throws Exception {
        Long id = orders.save(new Order("staff", Instant.now())).getId();
        orders.deleteById(id);

        read(id, "staff", "Staff@123")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Không tìm thấy đơn hàng " + id));
    }

    private ResultActions place(String body) throws Exception {
        return mvc.perform(order(body));
    }

    private static MockHttpServletRequestBuilder order(String body) {
        return post("/api/orders").with(user("staff").roles("STAFF"))
                .contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private void assertNothingChanged() {
        assertThat(movements.count()).isZero();
        assertStock(50, 10);
        assertThat(orders.count()).isZero();
    }

    private void assertStock(int tp001, int dm001) {
        assertThat(stock.quantity("TP001")).isEqualTo(tp001);
        assertThat(stock.quantity("DM001")).isEqualTo(dm001);
    }

    private ResultActions read(Long id, String username, String password) throws Exception {
        return mvc.perform(get("/api/orders/{id}", id).with(httpBasic(username, password)));
    }
}
