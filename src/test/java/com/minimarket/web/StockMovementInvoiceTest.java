package com.minimarket.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.minimarket.aspect.AuditEntry;
import com.minimarket.aspect.AuditLog;
import com.minimarket.entity.StockMovement;
import com.minimarket.entity.StockMovementType;
import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.repository.StockMovementRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@WithMockUser(username = "staff", roles = "STAFF")
class StockMovementInvoiceTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private StockMovementRepository movements;

    @Autowired
    private AuditLog auditLog;

    @BeforeEach
    void setUp() {
        stock.load();
    }

    @AfterEach
    void tearDown() {
        stock.clear();
    }

    @Test
    void importWithInvoiceSavesMovementAndStock() throws Exception {
        importWithInvoice("\"HD-001\"")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.before").value(50))
                .andExpect(jsonPath("$.after").value(80));

        assertThat(stock.quantity("TP001")).isEqualTo(80);
        StockMovement saved = onlyMovement();
        assertThat(saved.getType()).isEqualTo(StockMovementType.IN);
        assertThat(saved.getProduct().getId()).isEqualTo(stock.productId("TP001"));
        assertThat(saved.getQuantity()).isEqualTo(30);
        assertThat(saved.getSupplierInvoiceNo()).isEqualTo("HD-001");
        assertThat(saved.getCreatedBy()).isEqualTo("staff");
        assertThat(saved.getCreatedAt()).isNotNull();
    }

    @Test
    void importWithoutInvoiceIsSaved() throws Exception {
        importWithInvoice("null").andExpect(status().isOk());

        assertThat(stock.quantity("TP001")).isEqualTo(80);
        assertThat(onlyMovement().getSupplierInvoiceNo()).isNull();
    }

    @Test
    void exportSavesMovementAndStock() throws Exception {
        export(4).andExpect(status().isOk());

        assertThat(stock.quantity("DM001")).isEqualTo(6);
        StockMovement saved = onlyMovement();
        assertThat(saved.getType()).isEqualTo(StockMovementType.OUT);
        assertThat(saved.getQuantity()).isEqualTo(4);
    }

    @ParameterizedTest
    @ValueSource(strings = {"ERR-001", " ERR-001", "", "   "})
    void invalidInvoiceRollsBackMovementAndStock(String invoiceNo) throws Exception {
        String detail = "Số hóa đơn \"%s\" không hợp lệ".formatted(invoiceNo);

        importWithInvoice("\"" + invoiceNo + "\"")
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value(detail))
                .andExpect(jsonPath("$.errors.supplierInvoiceNo").value(detail));

        assertThat(movements.count()).isZero();
        assertThat(stock.quantity("TP001")).isEqualTo(50);
        AuditEntry last = auditLog.findAll().getLast();
        assertThat(last.outcome()).isEqualTo("FAILED: " + detail);
        assertThat(last.after()).isEqualTo(50);
    }

    @Test
    void invoiceLongerThanColumnReturns400() throws Exception {
        importWithInvoice("\"" + "A".repeat(51) + "\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.supplierInvoiceNo").exists());

        assertThat(movements.count()).isZero();
    }

    @Test
    void invoiceWithLineBreakIsRejectedBeforeLogging() throws Exception {
        int audits = auditLog.findAll().size();

        importWithInvoice("\"ERR\\nAUDIT EXPORT DM001\"")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.supplierInvoiceNo")
                        .value("Số hóa đơn không được chứa ký tự xuống dòng hoặc ký tự điều khiển"));

        assertThat(auditLog.findAll()).hasSize(audits);
        assertThat(movements.count()).isZero();
    }

    @Test
    void exportBeyondStockSavesNoMovement() throws Exception {
        export(999)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Không đủ tồn kho DM001: còn 10, yêu cầu 999"));

        assertThat(movements.count()).isZero();
        assertThat(stock.quantity("DM001")).isEqualTo(10);
    }

    private ResultActions importWithInvoice(String invoiceJson) throws Exception {
        return send("""
                {"type":"IN","productId":%d,"quantity":30,"supplierInvoiceNo":%s}"""
                .formatted(stock.productId("TP001"), invoiceJson));
    }

    private ResultActions export(int quantity) throws Exception {
        return send("""
                {"type":"OUT","productId":%d,"quantity":%d}""".formatted(stock.productId("DM001"), quantity));
    }

    private ResultActions send(String body) throws Exception {
        return mvc.perform(post("/api/stock-movements").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    private StockMovement onlyMovement() {
        assertThat(movements.count()).isEqualTo(1);
        return movements.findAll().getFirst();
    }
}
