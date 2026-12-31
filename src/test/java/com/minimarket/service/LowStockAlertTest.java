package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class LowStockAlertTest {

    @Autowired
    private ProductRepository repo;

    @Autowired
    private CategoryRepository categories;

    @Autowired
    private InventoryService service;

    @MockitoBean
    private StockAlertNotifier notifier;

    @Autowired
    private LowStockScanner scanner;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void setUp() {
        jdbc.update("update shedlock set lock_until = '2000-01-01 00:00:00'");
        Category food = categories.save(new Category("Thực phẩm"));
        Category crockery = categories.save(new Category("Đồ sứ"));
        repo.save(new Food("TP001", "Sữa tươi Vinamilk", 12, new BigDecimal("32000"), food,
                null, LocalDate.parse("2027-12-01"), null));
        repo.save(new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                "Minh Long", LocalDate.parse("2026-11-01")));
    }

    @AfterEach
    void tearDown() {
        repo.deleteAllInBatch();
        categories.deleteAllInBatch();
    }

    @Test
    void lowStockAlertIsSentAfterExportCommits() {
        service.exportStock("TP001", 8);

        verify(notifier).notifyLowStock(argThat(p -> p.getCode().equals("TP001") && p.getQuantity() == 4));
        verifyNoMoreInteractions(notifier);
    }

    @Test
    void scanAlertsOnlyProductsBelowThreshold() {
        Category electronics = categories.save(new Category("Điện máy"));
        repo.save(new Electronics("DM001", "Nồi cơm điện", 5, new BigDecimal("1290000"), electronics, null, null));
        repo.save(new Electronics("DM002", "Quạt điện", 4, new BigDecimal("450000"), electronics, null, null));

        scanner.scan();

        verify(notifier).notifyLowStock(argThat(p -> p.getCode().equals("DM002")));
        verifyNoMoreInteractions(notifier);
    }

    @Test
    void scanIsSkippedWhileLockIsHeld() {
        service.exportStock("TP001", 8);
        clearInvocations(notifier);

        scanner.scan();
        scanner.scan();

        verify(notifier).notifyLowStock(argThat(p -> p.getCode().equals("TP001")));
        verifyNoMoreInteractions(notifier);
    }

    @Test
    void rolledBackBatchSendsNoLowStockAlert() {
        Map<String, Integer> items = new LinkedHashMap<>();
        items.put("TP001", 8);
        items.put("SS001", 100);

        var ex = assertThrows(BusinessException.class, () -> service.exportBatch(items));

        assertEquals("inventory.stock.insufficient", ex.getKey());
        verifyNoInteractions(notifier);
        assertEquals(12, repo.findByCode("TP001").orElseThrow().getQuantity());
    }
}
