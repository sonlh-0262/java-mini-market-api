package com.minimarket.aspect;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.AppConfig;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductService;
import java.util.Map;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class AspectBehaviorTest {

    private AnnotationConfigApplicationContext ctx;
    private InventoryService inventoryService;
    private ProductService productService;
    private StockChangeCounter counter;

    @BeforeEach
    void setUp() {
        ctx = new AnnotationConfigApplicationContext();
        ctx.register(AppConfig.class);
        ctx.registerBean(StockChangeCounter.class);
        ctx.refresh();
        M2Fixture.load(ctx.getBean(ProductRepository.class), ctx.getBean(CategoryRepository.class),
                ctx.getBean(SupplierRepository.class));
        inventoryService = ctx.getBean(InventoryService.class);
        productService = ctx.getBean(ProductService.class);
        counter = ctx.getBean(StockChangeCounter.class);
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
        var ex = assertThrows(IllegalStateException.class, () -> inventoryService.exportStock("SS001", 100));

        assertEquals("Không đủ tồn kho SS001: còn 60, yêu cầu 100", ex.getMessage());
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
    void selfInvocationInExportBatchSkipsStockAdvice() {
        inventoryService.exportBatch(Map.of("TP001", 1, "SS001", 2));

        assertEquals(0, counter.calls);
        assertEquals(11, productService.getByCode("TP001").getQuantity());
        assertEquals(58, productService.getByCode("SS001").getQuantity());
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
