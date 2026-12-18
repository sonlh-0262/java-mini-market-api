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
import java.util.function.Consumer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

class InventoryServiceConcurrencyTest {

    private static final int THREADS = 10;

    private AnnotationConfigApplicationContext ctx;
    private ProductRepository repo;
    private List<InventoryService> nodes;

    @BeforeEach
    void setUp() {
        ctx = new AnnotationConfigApplicationContext(TwoNodesConfig.class);
        repo = ctx.getBean(ProductRepository.class);
        nodes = List.of(ctx.getBean("firstNode", InventoryService.class),
                ctx.getBean("secondNode", InventoryService.class));
        Category crockery = ctx.getBean(CategoryRepository.class).save(new Category("Đồ sứ"));
        repo.save(new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                "Minh Long", LocalDate.parse("2026-11-01")));
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    void concurrentExportsFromTwoNodesNeverExceedStock() throws Exception {
        int succeeded = runOnBothNodes(node -> node.exportStock("SS001", 10));

        assertEquals(6, succeeded);
        assertEquals(0, repo.findByCode("SS001").orElseThrow().getQuantity());
    }

    @Test
    void concurrentImportsFromTwoNodesAreAllKept() throws Exception {
        int succeeded = runOnBothNodes(node -> node.importStock("SS001", 5));

        assertEquals(THREADS, succeeded);
        assertEquals(60 + THREADS * 5, repo.findByCode("SS001").orElseThrow().getQuantity());
    }

    private int runOnBothNodes(Consumer<InventoryService> action) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(THREADS);
        List<Future<Boolean>> results = new ArrayList<>();
        for (int i = 0; i < THREADS; i++) {
            InventoryService node = nodes.get(i % nodes.size());
            results.add(pool.submit(() -> {
                start.await();
                try {
                    action.accept(node);
                    return true;
                } catch (BusinessException e) {
                    return false;
                }
            }));
        }
        start.countDown();
        pool.shutdown();
        assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));
        int succeeded = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                succeeded++;
            }
        }
        return succeeded;
    }

    @Import(TestDataLabConfig.class)
    static class TwoNodesConfig {

        @Bean
        ProductService productService(ProductRepository repo, FoodRepository foodRepository) {
            return new ProductService(repo, foodRepository);
        }

        @Bean
        InventoryService firstNode(ProductRepository repo, ProductService productService) {
            return new InventoryService(repo, productService, product -> { }, 5);
        }

        @Bean
        InventoryService secondNode(ProductRepository repo, ProductService productService) {
            return new InventoryService(repo, productService, product -> { }, 5);
        }
    }
}
