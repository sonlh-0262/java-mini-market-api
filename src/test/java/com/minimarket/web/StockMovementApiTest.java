package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.aspect.AuditEntry;
import com.minimarket.aspect.AuditLog;
import com.minimarket.entity.Product;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.repository.ProductRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(roles = "ADMIN")
class StockMovementApiTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M3RestFixture fixture;

    @Autowired
    private ProductRepository products;

    @Autowired
    private AuditLog auditLog;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @ParameterizedTest
    @CsvSource({"IN, 5, 7", "OUT, 2, 0"})
    void movementChangesStockAndIsAudited(String type, int quantity, int after) throws Exception {
        move(type, fixture.productId("DM001"), quantity)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("DM001"))
                .andExpect(jsonPath("$.before").value(2))
                .andExpect(jsonPath("$.after").value(after));

        assertThat(product("DM001").getQuantity()).isEqualTo(after);
        AuditEntry last = auditLog.findAll().getLast();
        assertThat(last.before()).isEqualTo(2);
        assertThat(last.after()).isEqualTo(after);
    }

    @Test
    void exportingMoreThanStockReturns409AndKeepsStock() throws Exception {
        long version = product("DM001").getVersion();

        assertProblem(move("OUT", fixture.productId("DM001"), 5), 409)
                .andExpect(jsonPath("$.detail").value("Không đủ tồn kho DM001: còn 2, yêu cầu 5"))
                .andExpect(jsonPath("$.productCode").value("DM001"))
                .andExpect(jsonPath("$.requested").value(5))
                .andExpect(jsonPath("$.available").value(2));

        assertThat(product("DM001").getQuantity()).isEqualTo(2);
        assertThat(product("DM001").getVersion()).isEqualTo(version);
    }

    @Test
    void insufficientStockHasTypeAndDefaultsToVietnamese() throws Exception {
        assertProblem(move("OUT", fixture.productId("DM001"), 5), 409)
                .andExpect(jsonPath("$.type").value("https://api.minimarket.example/problems/insufficient-stock"))
                .andExpect(jsonPath("$.title").value("Không đủ hàng trong kho"));
    }

    @Test
    void englishClientGetsEnglishProblemWhileAuditStaysVietnamese() throws Exception {
        assertProblem(mvc.perform(movement("OUT", fixture.productId("DM001"), 5).header("Accept-Language", "en")), 409)
                .andExpect(jsonPath("$.title").value("Insufficient stock"))
                .andExpect(jsonPath("$.detail").value("Product DM001 has only 2 left, cannot take 5"));

        assertThat(auditLog.findAll().getLast().outcome())
                .isEqualTo("FAILED: Không đủ tồn kho DM001: còn 2, yêu cầu 5");
    }

    @Test
    void importingBeyondMaximumReturns409AndKeepsStock() throws Exception {
        assertProblem(move("IN", fixture.productId("DM001"), Integer.MAX_VALUE), 409)
                .andExpect(jsonPath("$.detail").value("Tồn kho DM001 vượt quá số lượng tối đa"));

        assertThat(product("DM001").getQuantity()).isEqualTo(2);
    }

    @ParameterizedTest
    @CsvSource({"IN", "OUT"})
    void unknownProductReturns404(String type) throws Exception {
        Long id = fixture.productId("DM001");
        products.deleteById(id);

        assertProblem(move(type, id, 1), 404)
                .andExpect(jsonPath("$.title").value("Không tìm thấy sản phẩm"))
                .andExpect(jsonPath("$.detail").value("Không tìm thấy hàng có id = " + id));
    }

    @ParameterizedTest
    @CsvSource({"IN", "OUT"})
    void oldIdDoesNotTouchProductRecreatedWithSameCode(String type) throws Exception {
        Long oldId = fixture.productId("DM001");
        fixture.clear();
        fixture.load();

        assertProblem(move(type, oldId, 1), 404);

        assertThat(product("DM001").getId()).isNotEqualTo(oldId);
        assertThat(product("DM001").getQuantity()).isEqualTo(2);
        assertThat(auditLog.findAll().getLast().code()).isEqualTo("id=" + oldId);
    }

    @Test
    void unsupportedAcceptIsRejectedBeforeStockChanges() throws Exception {
        assertProblem(mvc.perform(movement("OUT", fixture.productId("DM001"), 1)
                .accept(MediaType.APPLICATION_XML)), 406);

        assertThat(product("DM001").getQuantity()).isEqualTo(2);
    }

    private ResultActions move(String type, Long productId, int quantity) throws Exception {
        return mvc.perform(movement(type, productId, quantity));
    }

    private static MockHttpServletRequestBuilder movement(String type, Long productId, int quantity) {
        return post("/api/stock-movements").contentType(MediaType.APPLICATION_JSON).content("""
                {"type":"%s","productId":%d,"quantity":%d}""".formatted(type, productId, quantity));
    }

    private Product product(String code) {
        return products.findByCode(code).orElseThrow();
    }

    private static ResultActions assertProblem(ResultActions result, int status) throws Exception {
        return result.andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.timestamp").exists());
    }
}
