package com.minimarket.fixtures;

import com.minimarket.entity.Category;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.repository.AuditLogRepository;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.OrderRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class M4StockFixture {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final OrderRepository orders;
    private final StockMovementRepository movements;
    private final AuditLogRepository auditLogs;

    public M4StockFixture(ProductRepository products, CategoryRepository categories, OrderRepository orders,
                          StockMovementRepository movements, AuditLogRepository auditLogs) {
        this.products = products;
        this.categories = categories;
        this.orders = orders;
        this.movements = movements;
        this.auditLogs = auditLogs;
    }

    public void load() {
        Category food = categories.save(new Category("Thực phẩm"));
        Category electronics = categories.save(new Category("Điện máy"));
        products.saveAll(List.of(
                new Food("TP001", "Sữa tươi Vinamilk", 50, new BigDecimal("32000"), food,
                        null, LocalDate.parse("2027-12-01"), null),
                new Electronics("DM001", "Nồi cơm điện", 10, new BigDecimal("1290000"), electronics, 12, 0.7)));
    }

    public void clear() {
        orders.deleteAll();
        auditLogs.deleteAllInBatch();
        movements.deleteAllInBatch();
        products.deleteAllInBatch();
        categories.deleteAllInBatch();
    }

    public Long productId(String code) {
        return product(code).getId();
    }

    public int quantity(String code) {
        return product(code).getQuantity();
    }

    private Product product(String code) {
        return products.findByCode(code).orElseThrow();
    }
}
