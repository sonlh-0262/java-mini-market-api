package com.minimarket.aspect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.MiniMarketApiApplication;
import com.minimarket.exception.BusinessException;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class AuditAspectTest {

    private ConfigurableApplicationContext ctx;
    private InventoryService inventoryService;
    private ProductService productService;
    private AuditLog auditLog;

    @BeforeEach
    void setUp() {
        ctx = new SpringApplicationBuilder(MiniMarketApiApplication.class, StockReservation.class)
                .web(WebApplicationType.NONE)
                .profiles("test")
                .run();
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
    void concurrentExportsAreAuditedWithTheirOwnStock() throws Exception {
        int threads = 20;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<?>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                return inventoryService.exportStock("SS001", 1);
            }));
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));
        for (Future<?> result : results) {
            result.get();
        }

        List<AuditEntry> entries = auditLog.findAll();
        assertEquals(threads, entries.size());
        assertTrue(entries.stream().allMatch(e -> e.before() - e.after() == 1 && "SUCCESS".equals(e.outcome())));
        Set<Integer> befores = entries.stream().map(AuditEntry::before).collect(Collectors.toSet());
        assertEquals(IntStream.rangeClosed(41, 60).boxed().collect(Collectors.toSet()), befores);
        assertEquals(40, productService.getByCode("SS001").getQuantity());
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
