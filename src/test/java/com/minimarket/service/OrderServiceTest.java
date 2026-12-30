package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.minimarket.config.VatProperties;
import com.minimarket.dto.OrderItemRequest;
import com.minimarket.dto.OrderRequest;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.InsufficientStockException;
import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.repository.OrderRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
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
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class OrderServiceTest {

    @Autowired
    @Qualifier("orderService")
    private OrderService firstNode;

    @Autowired
    @Qualifier("secondNode")
    private OrderService secondNode;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private OrderRepository orders;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private StockAlertNotifier notifier;

    private final ExecutorService pool = Executors.newFixedThreadPool(8);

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
    void secondOrderWaitsAndSeesStockLeftByFirst() throws Exception {
        Future<?> second = new TransactionTemplate(transactionManager).execute(status -> {
            firstNode.placeOrder(order(item("DM001", 6)), "staff");
            Future<?> waiting = pool.submit(() -> secondNode.placeOrder(order(item("DM001", 6)), "staff"));
            assertThatThrownBy(() -> waiting.get(500, TimeUnit.MILLISECONDS)).isInstanceOf(TimeoutException.class);
            return waiting;
        });

        assertThatThrownBy(() -> second.get(30, TimeUnit.SECONDS))
                .isInstanceOf(ExecutionException.class)
                .cause()
                .isInstanceOfSatisfying(InsufficientStockException.class,
                        ex -> assertThat(ex.getAvailable()).isEqualTo(4));
        assertThat(stock.quantity("DM001")).isEqualTo(4);
        assertThat(orders.count()).isEqualTo(1);
    }

    @Test
    void ordersWithItemsInOppositeOrderDoNotDeadlock() throws Exception {
        List<Future<?>> results = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            results.add(pool.submit(() ->
                    firstNode.placeOrder(order(item("DM001", 1), item("TP001", 1)), "staff")));
            results.add(pool.submit(() ->
                    secondNode.placeOrder(order(item("TP001", 1), item("DM001", 1)), "staff")));
        }
        for (Future<?> result : results) {
            result.get(30, TimeUnit.SECONDS);
        }

        assertThat(stock.quantity("DM001")).isZero();
        assertThat(stock.quantity("TP001")).isEqualTo(40);
        assertThat(orders.count()).isEqualTo(10);
    }

    @Test
    void lowStockAlertIsSentOncePerProduct() {
        firstNode.placeOrder(order(item("TP001", 1), item("DM001", 4), item("DM001", 3)), "staff");

        verify(notifier).notifyLowStock(argThat(p -> p.getCode().equals("DM001") && p.getQuantity() == 3));
        verifyNoMoreInteractions(notifier);
    }

    @Test
    void rolledBackOrderSendsNoAlert() {
        assertThatThrownBy(() -> firstNode.placeOrder(order(item("DM001", 9), item("TP001", 51)), "staff"))
                .isInstanceOf(InsufficientStockException.class);

        verifyNoInteractions(notifier);
        assertThat(stock.quantity("DM001")).isEqualTo(10);
        assertThat(orders.count()).isZero();
    }

    private static OrderRequest order(OrderItemRequest... items) {
        return new OrderRequest(List.of(items));
    }

    private static OrderItemRequest item(String code, int quantity) {
        return new OrderItemRequest(code, quantity);
    }

    @TestConfiguration
    static class SecondNodeConfig {

        @Bean
        OrderService secondNode(OrderRepository orders, ProductRepository products,
                                StockMovementRepository movements, InventoryService inventoryService,
                                AuditLogService auditLogService, ErrorMessageResolver messageResolver,
                                VatProperties vat, Clock clock) {
            return new OrderService(orders, products, movements, inventoryService, auditLogService,
                    messageResolver, vat, clock);
        }
    }
}
