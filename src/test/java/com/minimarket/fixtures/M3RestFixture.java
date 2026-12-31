package com.minimarket.fixtures;

import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Supplier;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import com.minimarket.repository.SupplierRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
public class M3RestFixture {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final SupplierRepository suppliers;
    private final StockMovementRepository movements;

    public M3RestFixture(ProductRepository products, CategoryRepository categories, SupplierRepository suppliers,
                         StockMovementRepository movements) {
        this.products = products;
        this.categories = categories;
        this.suppliers = suppliers;
        this.movements = movements;
    }

    public void load() {
        Category food = categories.save(new Category("Thực phẩm"));
        Category crockery = categories.save(new Category("Đồ sứ"));
        Category electronics = categories.save(new Category("Điện máy"));
        Supplier dairy = suppliers.save(new Supplier("Sữa Việt", "028-0000-0101", "sales@suaviet.local"));
        products.saveAll(List.of(
                new Food("TP001", "Sữa tươi Vinamilk", 12, new BigDecimal("32000"), food,
                        LocalDate.parse("2026-12-01"), LocalDate.parse("2027-01-15"), dairy),
                new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                        "Minh Long", LocalDate.parse("2026-11-01")),
                new Electronics("DM001", "Nồi cơm điện", 2, new BigDecimal("1290000"), electronics, 12, 0.7)));
    }

    public void loadSamples(int count) {
        Category food = categories.findByName("Thực phẩm").orElseThrow();
        products.saveAll(IntStream.rangeClosed(1, count)
                .mapToObj(i -> new Food("TP%d".formatted(100 + i), "Hàng mẫu " + i, 10,
                        BigDecimal.valueOf(i * 1000L), food, null, LocalDate.parse("2027-12-01"), null))
                .toList());
    }

    public void clear() {
        movements.deleteAllInBatch();
        products.deleteAllInBatch();
        suppliers.deleteAllInBatch();
        categories.deleteAllInBatch();
    }

    public Long productId(String code) {
        return products.findByCode(code).orElseThrow().getId();
    }

    public Long categoryId(String name) {
        return categories.findByName(name).orElseThrow().getId();
    }

    public Long supplierId() {
        return suppliers.findFirstByName("Sữa Việt").orElseThrow().getId();
    }
}
