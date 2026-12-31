package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minimarket.config.StockProperties;
import com.minimarket.dto.StockChange;
import com.minimarket.exception.InsufficientStockException;
import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import java.time.Clock;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class StockMovementConcurrencyTest {

    @Autowired
    @Qualifier("inventoryService")
    private InventoryService firstNode;

    @Autowired
    @Qualifier("secondNode")
    private InventoryService secondNode;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private StockMovementRepository movements;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private final ExecutorService pool = Executors.newSingleThreadExecutor();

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
    void secondExportWaitsAndSeesStockLeftByFirst() {
        Long id = stock.productId("DM001");
        Future<StockChange> second = new TransactionTemplate(transactionManager).execute(status -> {
            firstNode.stockOut(id, 6, "staff");
            Future<StockChange> waiting = pool.submit(() -> secondNode.stockOut(id, 6, "staff"));
            assertThatThrownBy(() -> waiting.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            return waiting;
        });

        assertThatThrownBy(() -> second.get(30, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .hasCauseInstanceOf(InsufficientStockException.class);
        assertThat(stock.quantity("DM001")).isEqualTo(4);
        assertThat(movements.count()).isEqualTo(1);
    }

    @TestConfiguration
    static class SecondNodeConfig {

        @Bean
        InventoryService secondNode(ProductRepository products, ProductService productService,
                                    StockMovementRepository movements, InvoiceVerifier invoiceVerifier, Clock clock) {
            return new InventoryService(products, productService, event -> { },
                    new StockProperties(5, 20), product -> { }, movements, invoiceVerifier, clock);
        }
    }
}
