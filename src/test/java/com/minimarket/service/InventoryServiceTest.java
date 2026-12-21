package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.dto.StockChange;
import com.minimarket.entity.Category;
import com.minimarket.entity.Food;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.FoodRepository;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestDataLabConfig.class)
@Transactional
class InventoryServiceTest {

    @Autowired
    private ProductRepository repo;

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    private final List<Object> events = new ArrayList<>();
    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(repo, new ProductService(repo, foodRepository), events::add, 5);
        Category food = categoryRepository.save(new Category("Thực phẩm"));
        repo.save(new Food("TP001", "Sữa tươi Vinamilk", 12, new BigDecimal("32000"), food, null, null, null));
    }

    @Test
    void importStockIncreasesQuantity() {
        StockChange change = service.importStock("TP001", 8);

        assertEquals(new StockChange("TP001", 12, 20), change);
        assertEquals(20, repo.findByCodeIgnoreCase("TP001").orElseThrow().getQuantity());
        assertTrue(events.isEmpty());
    }

    @Test
    void importUnknownCodeIsRejected() {
        var ex = assertThrows(BusinessException.class, () -> service.importStock("XX999", 5));

        assertEquals("product.not-found", ex.getKey());
        assertEquals(12, repo.findByCode("TP001").orElseThrow().getQuantity());
    }

    @Test
    void exportReturnsStockBeforeAndAfterForNormalizedCode() {
        StockChange change = service.exportStock(" tp001 ", 3);

        assertEquals(new StockChange("TP001", 12, 9), change);
        assertEquals(9, repo.findByCode("TP001").orElseThrow().getQuantity());
    }

    @Test
    void exportMoreThanStockIsRejected() {
        var ex = assertThrows(BusinessException.class, () -> service.exportStock("TP001", 15));

        assertEquals("inventory.stock.insufficient", ex.getKey());
        assertArrayEquals(new Object[] {"TP001", 12, 15}, ex.getArgs());
        assertEquals(12, repo.findByCodeIgnoreCase("TP001").orElseThrow().getQuantity());
        assertTrue(events.isEmpty());
    }

    @Test
    void lowStockPublishesEvent() {
        service.exportStock("TP001", 10);

        assertEquals(List.of("TP001"), events.stream()
                .map(event -> ((LowStockEvent) event).product().getCode()).toList());
    }
}
