package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.minimarket.entity.AuditLog;
import com.minimarket.entity.Product;
import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.repository.AuditLogRepository;
import com.minimarket.repository.ProductRepository;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class OptimisticLockingTest {

    @Autowired
    private ProductRepository products;

    @Autowired
    private AuditLogRepository auditLogs;

    @Autowired
    private AuditLogService auditLogService;

    @Autowired
    private ProductService productService;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final ExecutorService pool = Executors.newFixedThreadPool(2);

    @BeforeEach
    void setUp() {
        stock.load();
    }

    @AfterEach
    void tearDown() {
        pool.shutdownNow();
        stock.clear();
    }

    @Test
    void savingStaleProductIsRejected() {
        Product first = products.findByCode("DM001").orElseThrow();
        Product second = products.findByCode("DM001").orElseThrow();
        first.decreaseStock(6);
        second.decreaseStock(6);

        products.save(first);

        assertThrows(ObjectOptimisticLockingFailureException.class, () -> products.save(second));
        Product saved = products.findByCode("DM001").orElseThrow();
        assertThat(saved.getQuantity()).isEqualTo(4);
        assertThat(saved.getVersion()).isEqualTo(first.getVersion() + 1);
    }

    @Test
    void deletingWithStaleVersionIsRejected() {
        Product product = products.findByCode("DM001").orElseThrow();
        inventoryService.stockOut(product.getId(), 1, "staff");

        assertThrows(ObjectOptimisticLockingFailureException.class,
                () -> productService.delete(product.getId(), product.getVersion()));
        assertThat(stock.quantity("DM001")).isEqualTo(9);
    }

    @Test
    void oneOfTwoConcurrentSalesIsRejectedAndBothAuditLogsAreKept() throws Exception {
        CyclicBarrier bothHaveRead = new CyclicBarrier(2);
        Callable<Boolean> sale = () -> {
            try {
                new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
                    Product product = products.findByCode("DM001").orElseThrow();
                    await(bothHaveRead);
                    auditLogService.record("STOCK_OUT", "DM001 x 6");
                    product.decreaseStock(6);
                });
                return true;
            } catch (ObjectOptimisticLockingFailureException ex) {
                return false;
            }
        };

        List<Future<Boolean>> results = List.of(pool.submit(sale), pool.submit(sale));

        assertThat(List.of(results.get(0).get(30, TimeUnit.SECONDS), results.get(1).get(30, TimeUnit.SECONDS)))
                .containsExactlyInAnyOrder(true, false);
        assertThat(stock.quantity("DM001")).isEqualTo(4);
        assertThat(auditLogs.findAll()).extracting(AuditLog::getAction).containsExactly("STOCK_OUT", "STOCK_OUT");
    }

    private static void await(CyclicBarrier barrier) {
        try {
            barrier.await(10, TimeUnit.SECONDS);
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
