package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.FoodRepository;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;

class LowStockAlertTest {

    private AnnotationConfigApplicationContext ctx;
    private ProductRepository repo;
    private InventoryService service;
    private RecordingNotifier notifier;

    @BeforeEach
    void setUp() {
        ctx = new AnnotationConfigApplicationContext(AlertConfig.class);
        repo = ctx.getBean(ProductRepository.class);
        service = ctx.getBean(InventoryService.class);
        notifier = ctx.getBean(RecordingNotifier.class);
        CategoryRepository categories = ctx.getBean(CategoryRepository.class);
        Category food = categories.save(new Category("Thực phẩm"));
        Category crockery = categories.save(new Category("Đồ sứ"));
        repo.save(new Food("TP001", "Sữa tươi Vinamilk", 12, new BigDecimal("32000"), food, null, null, null));
        repo.save(new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                "Minh Long", LocalDate.parse("2026-11-01")));
    }

    @AfterEach
    void tearDown() {
        ctx.close();
    }

    @Test
    void lowStockAlertIsSentAfterExportCommits() {
        service.exportStock("TP001", 8);

        assertEquals(List.of("TP001:4"), notifier.received());
    }

    @Test
    void rolledBackBatchSendsNoLowStockAlert() {
        Map<String, Integer> items = new LinkedHashMap<>();
        items.put("TP001", 8);
        items.put("SS001", 100);

        var ex = assertThrows(BusinessException.class, () -> service.exportBatch(items));

        assertEquals("inventory.stock.insufficient", ex.getKey());
        assertTrue(notifier.received().isEmpty());
        assertEquals(12, repo.findByCode("TP001").orElseThrow().getQuantity());
    }

    static class RecordingNotifier implements StockAlertNotifier {

        private final List<String> alerts = new CopyOnWriteArrayList<>();

        @Override
        public void lowStock(Product product) {
            alerts.add(product.getCode() + ":" + product.getQuantity());
        }

        List<String> received() {
            return alerts;
        }
    }

    @Import(TestDataLabConfig.class)
    static class AlertConfig {

        @Bean
        RecordingNotifier recordingNotifier() {
            return new RecordingNotifier();
        }

        @Bean
        ProductService productService(ProductRepository repo, FoodRepository foodRepository) {
            return new ProductService(repo, foodRepository);
        }

        @Bean
        InventoryService inventoryService(ProductRepository repo, ProductService productService,
                                          ApplicationEventPublisher events) {
            return new InventoryService(repo, productService, events, 5);
        }

        @Bean
        LowStockAlertListener lowStockAlertListener(RecordingNotifier notifier) {
            return new LowStockAlertListener(notifier);
        }
    }
}
