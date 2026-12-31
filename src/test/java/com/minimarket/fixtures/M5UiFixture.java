package com.minimarket.fixtures;

import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.Supplier;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import com.minimarket.repository.SupplierRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.stream.IntStream;
import org.springframework.stereotype.Component;

@Component
public class M5UiFixture {

    private final ProductRepository products;
    private final CategoryRepository categories;
    private final SupplierRepository suppliers;
    private final StockMovementRepository movements;

    public M5UiFixture(ProductRepository products, CategoryRepository categories, SupplierRepository suppliers,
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
        products.save(new Electronics("DM001", "Nồi cơm điện", 10, new BigDecimal("1290000"), electronics, 12, 0.7));
        products.save(new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                "Minh Long", LocalDate.parse("2026-11-01")));
        products.save(new Food("TP001", "Sữa tươi 1L", 50, new BigDecimal("32000"), food,
                LocalDate.parse("2026-12-01"), LocalDate.parse("2027-01-15"), dairy));
        products.saveAll(IntStream.rangeClosed(101, 122)
                .mapToObj(i -> new Food("TP" + i, "Hàng mẫu " + i, 30, new BigDecimal("10000"), food,
                        null, LocalDate.parse("2027-12-01"), null))
                .toList());
    }

    public void clear() {
        movements.deleteAllInBatch();
        products.deleteAllInBatch();
        suppliers.deleteAllInBatch();
        categories.deleteAllInBatch();
    }

    public Product product(String code) {
        return products.findByCode(code).orElseThrow();
    }

    public long productCount() {
        return products.count();
    }

    public Long categoryId(String name) {
        return categories.findByName(name).orElseThrow().getId();
    }
}
