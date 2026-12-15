package com.minimarket.fixtures;

import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Supplier;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public class SampleDataSeeder {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    public SampleDataSeeder(ProductRepository productRepository, CategoryRepository categoryRepository,
                            SupplierRepository supplierRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
    }

    public void seed() {
        if (productRepository.count() != 0) {
            return;
        }
        Category food = categoryRepository.save(new Category("Thực phẩm"));
        Category crockery = categoryRepository.save(new Category("Đồ sứ"));
        Category electronics = categoryRepository.save(new Category("Điện máy"));
        Supplier dairy = supplierRepository.save(new Supplier("Sữa Việt", "028-0000-0101", "sales@suaviet.local"));
        Supplier grocery = supplierRepository.save(new Supplier("Tạp hóa Sài Gòn", "028-0000-0102", "order@taphoasg.local"));

        productRepository.saveAll(List.of(
                new Food("TP001", "Sữa tươi Vinamilk", 12, new BigDecimal("32000"), food,
                        LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 15), dairy),
                new Food("TP002", "Bánh mì sandwich", 30, new BigDecimal("25000"), food,
                        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20), grocery),
                new Food("TP003", "Mì gói Hảo Hảo", 200, new BigDecimal("4500"), food,
                        LocalDate.of(2026, 10, 1), LocalDate.of(2027, 4, 1), grocery),
                new Food("TP004", "Nước mắm Nam Ngư", 40, new BigDecimal("38000"), food,
                        LocalDate.of(2026, 6, 1), LocalDate.of(2028, 6, 1), grocery),
                new Food("TP005", "Sữa chua Vinamilk", 3, new BigDecimal("55000"), food,
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 25), dairy),
                new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                        "Minh Long", LocalDate.of(2026, 11, 1)),
                new Crockery("SS002", "Đĩa sứ trắng", 40, new BigDecimal("65000"), crockery,
                        "Minh Long", LocalDate.of(2026, 11, 1)),
                new Crockery("SS003", "Ấm trà sứ", 8, new BigDecimal("320000"), crockery,
                        "Bát Tràng", LocalDate.of(2026, 10, 15)),
                new Crockery("SS004", "Cốc sứ in hoa", 100, new BigDecimal("15000"), crockery,
                        "Bát Tràng", LocalDate.of(2026, 10, 15)),
                new Electronics("DM001", "Nồi cơm điện", 2, new BigDecimal("1290000"), electronics, 12, 0.7),
                new Electronics("DM002", "Ấm siêu tốc", 15, new BigDecimal("450000"), electronics, 12, 1.8),
                new Electronics("DM003", "Quạt điện", 7, new BigDecimal("650000"), electronics, 24, 0.05)));
    }
}
