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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class InventoryServiceTest {

    private final ProductRepository repo = new InMemoryProductRepository();
    private final List<Product> alerts = new ArrayList<>();
    private final InventoryService service = new InventoryService(repo, new ProductService(repo), alerts::add, 5);

    @BeforeEach
    void setUp() {
        repo.save(new Product("TP001", "Sữa tươi Vinamilk", ProductType.FOOD, 12, new BigDecimal("32000")));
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
}
