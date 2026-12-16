package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.FoodRepository;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;

class InventoryServiceConcurrencyTest {

    private AnnotationConfigApplicationContext ctx;
    private ProductRepository repo;
    private InventoryService service;

    @BeforeEach
    void setUp() {
        ctx = new AnnotationConfigApplicationContext(TestDataLabConfig.class);
        repo = ctx.getBean(ProductRepository.class);
        ProductService productService = new ProductService(repo, ctx.getBean(FoodRepository.class));
        service = new InventoryService(repo, productService, product -> { }, 5);
        Category crockery = ctx.getBean(CategoryRepository.class).save(new Category("Đồ sứ"));
        repo.save(new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                "Minh Long", LocalDate.parse("2026-11-01")));
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    void concurrentExportsNeverExceedStock() throws Exception {
        int threads = 10;
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            results.add(pool.submit(() -> {
                start.await();
                try {
                    service.exportStock("SS001", 10);
                    return true;
                } catch (BusinessException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(30, TimeUnit.SECONDS));

        int succeeded = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                succeeded++;
            }
        }
        assertEquals(6, succeeded);
        assertEquals(0, repo.findByCodeIgnoreCase("SS001").orElseThrow().getQuantity());
    }
}
