package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.StockProperties;
import com.minimarket.dto.StockChange;
import com.minimarket.entity.Category;
import com.minimarket.entity.Food;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class InventoryServiceTest {

    @Autowired
    private ProductRepository repo;

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private StockMovementRepository movements;

    private final List<Object> events = new ArrayList<>();
    private InventoryService service;

    @BeforeEach
    void setUp() {
        service = new InventoryService(repo, productService, events::add,
                new StockProperties(5, 20), product -> { }, movements, new InvoiceVerifier(), Clock.systemUTC());
        Category food = categoryRepository.save(new Category("Thực phẩm"));
        repo.save(new Food("TP001", "Sữa tươi Vinamilk", 12, new BigDecimal("32000"), food,
                null, LocalDate.parse("2027-12-01"), null));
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
        assertArrayEquals(new Object[] {"TP001", 12, 15L}, ex.getArgs());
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
