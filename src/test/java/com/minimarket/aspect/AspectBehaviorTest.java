package com.minimarket.aspect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.MiniMarketApiApplication;
import com.minimarket.exception.BusinessException;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

class AspectBehaviorTest {

    private ConfigurableApplicationContext ctx;
    private InventoryService inventoryService;
    private ProductService productService;
    private StockChangeCounter counter;
    private StockFailureCounter failures;

    @BeforeEach
    void setUp() {
        ctx = new SpringApplicationBuilder(MiniMarketApiApplication.class, StockChangeCounter.class, StockFailureCounter.class)
                .web(WebApplicationType.NONE)
                .profiles("test")
                .run();
        M2Fixture.load(ctx.getBean(ProductRepository.class), ctx.getBean(CategoryRepository.class),
                ctx.getBean(SupplierRepository.class));
        inventoryService = ctx.getBean(InventoryService.class);
        productService = ctx.getBean(ProductService.class);
        counter = ctx.getBean(StockChangeCounter.class);
        failures = ctx.getBean(StockFailureCounter.class);
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    void inventoryServiceBeanIsCglibProxy() {
        assertTrue(AopUtils.isCglibProxy(inventoryService));
        assertTrue(inventoryService.getClass().getName().contains("$$SpringCGLIB$$"));
    }

    @Test
    void stockAdviceRunsOnceForEachExternalCall() {
        inventoryService.importStock("TP001", 5);
        inventoryService.exportStock("DM001", 1);

        assertEquals(2, counter.calls);
        assertEquals(17, productService.getByCode("TP001").getQuantity());
        assertEquals(1, productService.getByCode("DM001").getQuantity());
    }

    @Test
    void exportMoreThanStockStillThrowsAndKeepsData() {
        var ex = assertThrows(BusinessException.class, () -> inventoryService.exportStock("SS001", 100));

        assertEquals("inventory.stock.insufficient", ex.getKey());
        assertEquals("Không đủ tồn kho SS001: còn 60, yêu cầu 100",
                ctx.getBean(ErrorMessageResolver.class).resolve(ex, Locale.ROOT));
        assertEquals(60, productService.getByCode("SS001").getQuantity());
        assertEquals(1, counter.calls);
    }

    @Test
    void serviceResultIsReturnedThroughAroundAdvice() {
        var products = productService.findAll();

        assertNotNull(products);
        assertFalse(products.isEmpty());
    }

    @Test
    void exportBatchRollsBackEveryItemWhenOneFails() {
        Map<String, Integer> items = new LinkedHashMap<>();
        items.put("TP001", 1);
        items.put("SS001", 100);

        var ex = assertThrows(BusinessException.class, () -> inventoryService.exportBatch(items));

        assertEquals("inventory.stock.insufficient", ex.getKey());
        assertEquals(12, productService.getByCode("TP001").getQuantity());
        assertEquals(60, productService.getByCode("SS001").getQuantity());
    }

    @Test
    void selfInvocationInExportBatchSkipsStockAdvice() {
        inventoryService.exportBatch(Map.of("TP001", 1, "SS001", 2));

        assertEquals(0, counter.calls);
        assertEquals(11, productService.getByCode("TP001").getQuantity());
        assertEquals(58, productService.getByCode("SS001").getQuantity());
    }

    @Test
    void failureAdviceRunsForEveryRuntimeException() {
        assertKey("inventory.stock.insufficient", () -> inventoryService.exportStock("SS001", 100));
        assertKey("product.not-found", () -> inventoryService.exportStock("XX999", 1));
        assertKey("inventory.export.qty-positive", () -> inventoryService.exportStock("TP001", 0));

        assertEquals(3, failures.calls);
        assertEquals(60, productService.getByCode("SS001").getQuantity());
        assertEquals(12, productService.getByCode("TP001").getQuantity());
    }

    private void assertKey(String key, Runnable call) {
        assertEquals(key, assertThrows(BusinessException.class, call::run).getKey());
    }

    @Aspect
    static class StockFailureCounter {

        int calls;

        @AfterThrowing(pointcut = "com.minimarket.aspect.CommonPointcuts.stockChange()", throwing = "ex")
        void count(RuntimeException ex) {
            calls++;
        }
    }

    @Aspect
    static class StockChangeCounter {

        int calls;

        @Before("com.minimarket.aspect.CommonPointcuts.stockChange()")
        void count() {
            calls++;
        }
    }
}
