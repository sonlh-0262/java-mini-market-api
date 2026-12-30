package com.minimarket.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.minimarket.dto.StockOutRequest;
import com.minimarket.exception.InsufficientStockException;
import com.minimarket.fixtures.M4StockFixture;
import com.minimarket.repository.StockMovementRepository;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

@SpringBootTest
@ActiveProfiles("test")
class StockOutBatchTest {

    @Autowired
    private InventoryService inventoryService;

    @Autowired
    private M4StockFixture stock;

    @Autowired
    private StockMovementRepository movements;

    @BeforeEach
    void setUp() {
        stock.load();
    }

    @AfterEach
    void tearDown() {
        stock.clear();
    }

    @Test
    void failedItemRollsBackWholeBatch() {
        assertThatThrownBy(() -> inventoryService.stockOutBatch(batch(5, 999), "staff"))
                .isInstanceOf(InsufficientStockException.class);

        assertThat(movements.count()).isZero();
        assertThat(stock.quantity("TP001")).isEqualTo(50);
        assertThat(stock.quantity("DM001")).isEqualTo(10);
    }

    @Test
    void batchSavesOneMovementPerItem() {
        inventoryService.stockOutBatch(batch(5, 2), "staff");

        assertThat(movements.count()).isEqualTo(2);
        assertThat(stock.quantity("TP001")).isEqualTo(45);
        assertThat(stock.quantity("DM001")).isEqualTo(8);
    }

    private List<StockOutRequest> batch(int tp001, int dm001) {
        return List.of(new StockOutRequest(stock.productId("TP001"), tp001),
                new StockOutRequest(stock.productId("DM001"), dm001));
    }
}
