package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.InMemoryProductRepository;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InventoryServiceTest {

    private final ProductRepository repo = new InMemoryProductRepository();
    private final List<Product> alerts = new ArrayList<>();
    private final InventoryService service = new InventoryService(repo, new ProductService(repo), alerts::add, 5);

    @BeforeEach
    void setUp() {
        repo.save(new Product("TP001", "Sữa tươi Vinamilk", ProductType.FOOD, 12, new BigDecimal("32000")));
        repo.save(new Product("SS001", "Bát sứ Minh Long", ProductType.CROCKERY, 60, new BigDecimal("45000")));
    }

    @Test
    void importStockIncreasesQuantity() {
        service.importStock("TP001", 8);

        assertEquals(20, repo.findByCode("TP001").orElseThrow().getQuantity());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void exportMoreThanStockIsRejected() {
        var ex = assertThrows(BusinessException.class, () -> service.exportStock("TP001", 15));

        assertEquals("inventory.stock.insufficient", ex.getKey());
        assertArrayEquals(new Object[] {"TP001", 12, 15}, ex.getArgs());
        assertEquals(12, repo.findByCode("TP001").orElseThrow().getQuantity());
        assertTrue(alerts.isEmpty());
    }

    @Test
    void lowStockTriggersAlert() {
        service.exportStock("TP001", 10);

        assertEquals(List.of("TP001"), alerts.stream().map(Product::getCode).toList());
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
        assertTrue(pool.awaitTermination(10, TimeUnit.SECONDS));

        int succeeded = 0;
        for (Future<Boolean> result : results) {
            if (result.get()) {
                succeeded++;
            }
        }
        assertEquals(6, succeeded);
        assertEquals(0, repo.findByCode("SS001").orElseThrow().getQuantity());
    }
}
