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

public final class M2Fixture {

    private M2Fixture() {
    }

    public static void load(ProductRepository products, CategoryRepository categories, SupplierRepository suppliers) {
        Category food = categories.save(new Category("Thực phẩm"));
        Category crockery = categories.save(new Category("Đồ sứ"));
        Category electronics = categories.save(new Category("Điện máy"));
        Supplier dairy = suppliers.save(new Supplier("Sữa Việt", "028-0000-0101", "sales@suaviet.local"));
        Supplier grocery = suppliers.save(new Supplier("Tạp hóa Sài Gòn", "028-0000-0102", "order@taphoasg.local"));

        products.saveAll(List.of(
                food("TP001", "Sữa tươi Vinamilk", 12, "32000", food, "2026-12-01", "2027-01-15", dairy),
                food("TP002", "Bánh mì sandwich", 30, "25000", food, "2026-12-10", "2026-12-20", grocery),
                food("TP003", "Mì gói Hảo Hảo", 200, "4500", food, "2026-10-01", "2027-04-01", grocery),
                food("TP004", "Nước mắm Nam Ngư", 40, "38000", food, "2026-06-01", "2028-06-01", grocery),
                food("TP005", "Sữa chua Vinamilk", 3, "55000", food, "2026-12-05", "2026-12-25", dairy),
                crockery("SS001", "Bát sứ Minh Long", 60, "45000", crockery, "Minh Long", "2026-11-01"),
                crockery("SS002", "Đĩa sứ trắng", 40, "65000", crockery, "Minh Long", "2026-11-01"),
                crockery("SS003", "Ấm trà sứ", 8, "320000", crockery, "Bát Tràng", "2026-10-15"),
                crockery("SS004", "Cốc sứ in hoa", 100, "15000", crockery, "Bát Tràng", "2026-10-15"),
                new Electronics("DM001", "Nồi cơm điện", 2, new BigDecimal("1290000"), electronics, 12, 0.7),
                new Electronics("DM002", "Ấm siêu tốc", 15, new BigDecimal("450000"), electronics, 12, 1.8),
                new Electronics("DM003", "Quạt điện", 7, new BigDecimal("650000"), electronics, 24, 0.05)));
    }

    private static Food food(String code, String name, int qty, String price, Category category,
                             String mfgDate, String expDate, Supplier supplier) {
        return new Food(code, name, qty, new BigDecimal(price), category,
                LocalDate.parse(mfgDate), LocalDate.parse(expDate), supplier);
    }

    private static Crockery crockery(String code, String name, int qty, String price, Category category,
                                     String producer, String importDate) {
        return new Crockery(code, name, qty, new BigDecimal(price), category, producer,
                LocalDate.parse(importDate));
    }
}
