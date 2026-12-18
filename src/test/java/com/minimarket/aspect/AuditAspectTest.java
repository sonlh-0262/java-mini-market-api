package com.minimarket.aspect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.AppConfig;
import com.minimarket.config.TestDataLabConfig;
import com.minimarket.exception.BusinessException;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class AuditAspectTest {

    private AnnotationConfigApplicationContext ctx;
    private InventoryService inventoryService;
    private ProductService productService;
    private AuditLog auditLog;

    @BeforeEach
    void setUp() {
        ctx = new AnnotationConfigApplicationContext();
        ctx.register(AppConfig.class, TestDataLabConfig.class);
        ctx.registerBean(StockReservation.class);
        ctx.refresh();
        M2Fixture.load(ctx.getBean(ProductRepository.class), ctx.getBean(CategoryRepository.class),
                ctx.getBean(SupplierRepository.class));
        inventoryService = ctx.getBean(InventoryService.class);
        productService = ctx.getBean(ProductService.class);
        auditLog = ctx.getBean(AuditLog.class);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    void recordsImportFailedExportAndSuccessfulExportInOrder() {
        inventoryService.importStock("TP001", 5);
        assertThrows(BusinessException.class, () -> inventoryService.exportStock("SS001", 100));
        inventoryService.exportStock("DM001", 1);

        List<AuditEntry> entries = auditLog.findAll();
        assertEquals(3, entries.size());
        assertEntry(entries.get(0), "IMPORT", "TP001", 5, 12, 17, "SUCCESS");
        assertEntry(entries.get(1), "EXPORT", "SS001", 100, 60, 60,
                "FAILED: Không đủ tồn kho SS001: còn 60, yêu cầu 100");
        assertEntry(entries.get(2), "EXPORT", "DM001", 1, 2, 1, "SUCCESS");
        entries.forEach(e -> assertNotNull(e.at()));
    }

    @Test
    void codeWithSpacesAndLowerCaseIsAuditedWithRealStock() {
        inventoryService.exportStock(" tp001 ", 1);

        List<AuditEntry> entries = auditLog.findAll();
        assertEquals(1, entries.size());
        assertEntry(entries.get(0), "EXPORT", " tp001 ", 1, 12, 11, "SUCCESS");
    }

    @Test
    void readOnlyCallCreatesNoEntry() {
        productService.findAll();

        assertTrue(auditLog.findAll().isEmpty());
    }

    @Test
    void selfInvocationInExportBatchIsNotAudited() {
        inventoryService.exportBatch(Map.of("TP001", 1));

        assertTrue(auditLog.findAll().isEmpty());
        assertEquals(11, productService.getByCode("TP001").getQuantity());
    }

    @Test
    void successIsRecordedEvenWhenCallerFailsAfterServiceReturned() {
        assertThrows(IllegalStateException.class, () -> {
            inventoryService.exportStock("TP001", 1);
            throw new IllegalStateException("caller fails after service returned");
        });

        List<AuditEntry> entries = auditLog.findAll();
        assertEquals(1, entries.size());
        assertEntry(entries.get(0), "EXPORT", "TP001", 1, 12, 11, "SUCCESS");
    }

    @Test
    void auditedMethodNotReturningProductIsRecordedWithoutClassCast() {
        boolean reserved = ctx.getBean(StockReservation.class).reserve("TP001", 2);

        assertTrue(reserved);
        List<AuditEntry> entries = auditLog.findAll();
        assertEquals(2, entries.size());
        assertEntry(entries.get(0), "EXPORT", "TP001", 2, 12, 10, "SUCCESS");
        assertEntry(entries.get(1), "RESERVE", "TP001", 2, 12, 10, "SUCCESS");
    }

    static class StockReservation {

        private final InventoryService inventoryService;

        StockReservation(InventoryService inventoryService) {
            this.inventoryService = inventoryService;
        }

        @Audited(action = "RESERVE")
        public boolean reserve(String code, int qty) {
            inventoryService.exportStock(code, qty);
            return true;
        }
    }

    private void assertEntry(AuditEntry entry, String action, String code, int qty,
                             int before, int after, String outcome) {
        assertEquals(action, entry.action());
        assertEquals(code, entry.code());
        assertEquals(qty, entry.qty());
        assertEquals(before, entry.before());
        assertEquals(after, entry.after());
        assertEquals(outcome, entry.outcome());
    }
}
