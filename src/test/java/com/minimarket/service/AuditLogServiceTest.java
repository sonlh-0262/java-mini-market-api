package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

import com.minimarket.dto.OrderItemRequest;
import com.minimarket.dto.OrderRequest;
import com.minimarket.entity.AuditLog;
import com.minimarket.exception.InsufficientStockException;
import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.repository.AuditLogRepository;
import com.minimarket.repository.OrderRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.UnexpectedRollbackException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest
@ActiveProfiles("test")
class AuditLogServiceTest {

    @Autowired
    private OrderService orderService;

    @Autowired
    private OrderWithLoyalty orderWithLoyalty;

    @MockitoSpyBean
    private AuditLogService auditLogService;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private OrderRepository orders;

    @Autowired
    private AuditLogRepository auditLogs;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @BeforeEach
    void setUp() {
        stock.load();
    }

    @AfterEach
    void tearDown() {
        stock.clear();
    }

    @Test
    void failedOrderIsAuditedAlthoughItRollsBack() {
        assertThatThrownBy(() -> orderService.placeOrder(order(20), "staff"))
                .isInstanceOf(InsufficientStockException.class);

        assertThat(auditLogs.findAll()).singleElement().satisfies(log -> {
            assertThat(log.getAction()).isEqualTo("ORDER_FAILED");
            assertThat(log.getDetail()).isEqualTo("staff: Không đủ tồn kho DM001: còn 10, yêu cầu 20");
            assertThat(log.getCreatedAt()).isNotNull();
        });
        assertNoOrder();
    }

    @Test
    void auditErrorDoesNotHideInsufficientStock() {
        doThrow(new CannotCreateTransactionException("no connection")).when(auditLogService).record(any(), any());

        assertThatThrownBy(() -> orderService.placeOrder(order(20), "staff"))
                .isInstanceOf(InsufficientStockException.class);

        assertNoOrder();
    }

    @Test
    void successfulOrderIsNotAudited() {
        orderService.placeOrder(order(2), "staff");

        assertThat(auditLogs.count()).isZero();
        assertThat(orders.count()).isEqualTo(1);
    }

    @ParameterizedTest
    @CsvSource({"REQUIRED, 0", "REQUIRES_NEW, 1"})
    void onlyRequiresNewSurvivesOuterRollback(Propagation propagation, int saved) {
        TransactionTemplate inner = new TransactionTemplate(transactionManager);
        inner.setPropagationBehavior(propagation.value());

        new TransactionTemplate(transactionManager).executeWithoutResult(outer -> {
            inner.executeWithoutResult(status ->
                    auditLogs.save(new AuditLog("ORDER_FAILED", propagation.name(), Instant.now())));
            outer.setRollbackOnly();
        });

        assertThat(auditLogs.count()).isEqualTo(saved);
    }

    @Test
    void swallowedLoyaltyErrorStillRollsBackOrder() {
        assertThatThrownBy(() -> orderWithLoyalty.placeOrder(order(2), "staff"))
                .isInstanceOf(UnexpectedRollbackException.class);

        assertNoOrder();
    }

    private void assertNoOrder() {
        assertThat(orders.count()).isZero();
        assertThat(stock.quantity("DM001")).isEqualTo(10);
    }

    private static OrderRequest order(int quantity) {
        return new OrderRequest(List.of(new OrderItemRequest("DM001", quantity)));
    }

    static class LoyaltyService {

        @Transactional
        public void addPoints(String username) {
            throw new IllegalStateException(username);
        }
    }

    static class OrderWithLoyalty {

        private final OrderService orderService;
        private final LoyaltyService loyaltyService;

        OrderWithLoyalty(OrderService orderService, LoyaltyService loyaltyService) {
            this.orderService = orderService;
            this.loyaltyService = loyaltyService;
        }

        @Transactional
        public void placeOrder(OrderRequest request, String username) {
            orderService.placeOrder(request, username);
            try {
                loyaltyService.addPoints(username);
            } catch (IllegalStateException ex) {
                assertThat(ex).hasMessage(username);
            }
        }
    }

    @TestConfiguration
    @Import({LoyaltyService.class, OrderWithLoyalty.class})
    static class LoyaltyConfig {
    }
}
