package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.minimarket.autoconfigure.LowStockNotifier;
import com.minimarket.autoconfigure.LowStockProperties;
import com.minimarket.dto.ProductRequest;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import com.minimarket.fixtures.M3RestFixture;
import com.minimarket.repository.ProductRepository;
import java.time.LocalDate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@SpringBootTest(properties = {"minimarket.low-stock.enabled=true", "minimarket.stock.low-threshold=10"})
@ActiveProfiles("test")
class QuantityChangeAlertTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository products;

    @Autowired
    private M3RestFixture fixture;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private LowStockProperties lowStock;

    @MockitoSpyBean
    private StockAlertNotifier exportNotifier;

    @MockitoSpyBean
    private LowStockNotifier notifier;

    @BeforeEach
    void setUp() {
        fixture.load();
    }

    @AfterEach
    void tearDown() {
        fixture.clear();
    }

    @Test
    void changedQuantityIsCheckedAfterCommit() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            updateQuantity(3);
            verifyNoInteractions(notifier);
        });

        verify(notifier).check("TP001", 3);
        verifyNoMoreInteractions(notifier);
    }

    @Test
    void unchangedQuantityIsNotChecked() {
        updateQuantity(12);

        verifyNoInteractions(notifier);
    }

    @Test
    void rolledBackUpdateIsNotChecked() {
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            updateQuantity(3);
            status.setRollbackOnly();
        });

        verifyNoInteractions(notifier);
        assertThat(products.findByCode("TP001").orElseThrow().getQuantity()).isEqualTo(12);
    }

    @Test
    void configuredThresholdAppliesToUpdateAndExport() {
        inventoryService.exportStock("TP001", 3);

        verify(exportNotifier).notifyLowStock(any());
        assertThat(lowStock.threshold()).isEqualTo(10);
    }

    private void updateQuantity(int quantity) {
        Product milk = products.findByCode("TP001").orElseThrow();
        productService.update(milk.getId(), new ProductRequest("TP001", milk.getName(), ProductType.FOOD, quantity,
                milk.getPrice(), fixture.categoryId("Thực phẩm"), null, LocalDate.parse("2027-12-01"),
                null, null, null, null, null),
                milk.getVersion());
    }
}
