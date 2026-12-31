package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.StockProperties;
import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import java.math.BigDecimal;
import java.time.Clock;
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
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class InventoryServiceConcurrencyTest {

    private static final int THREADS = 10;

    @Autowired
    private ProductRepository repo;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private List<InventoryService> nodes;

    @BeforeEach
    void setUp() {
        assertEquals(2, nodes.size());
        Category crockery = categories.save(new Category("Đồ sứ"));
        repo.save(new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                "Minh Long", LocalDate.parse("2026-11-01")));
    }

    @AfterEach
    void tearDown() {
        repo.deleteAllInBatch();
        categories.deleteAllInBatch();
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

    @TestConfiguration
    static class SecondNodeConfig {

        @Bean
        InventoryService secondNode(ProductRepository repo, ProductService productService,
                                    StockMovementRepository movements) {
            return new InventoryService(repo, productService, event -> { },
                    new StockProperties(5, 20), product -> { }, movements, new InvoiceVerifier(), Clock.systemUTC());
        }
    }
}
