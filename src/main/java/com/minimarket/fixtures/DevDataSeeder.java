package com.minimarket.fixtures;

import com.minimarket.entity.AppUser;
import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.Role;
import com.minimarket.entity.Supplier;
import com.minimarket.repository.AppUserRepository;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public DevDataSeeder(ProductRepository productRepository, CategoryRepository categoryRepository,
                         SupplierRepository supplierRepository, AppUserRepository appUserRepository,
                         PasswordEncoder passwordEncoder) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        productRepository.saveAll(sampleProducts().stream()
                .filter(product -> !productRepository.existsByCode(product.getCode()))
                .toList());
        seedUser("admin", "Admin@123", Role.ADMIN);
        seedUser("staff", "Staff@123", Role.STAFF);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        log.info("Mini Market API sẵn sàng, có {} sản phẩm", productRepository.count());
    }

    private List<Product> sampleProducts() {
        Category food = category("Thực phẩm");
        Category crockery = category("Đồ sứ");
        Category electronics = category("Điện máy");
        Supplier dairy = supplier("Sữa Việt", "028-0000-0101", "sales@suaviet.local");
        Supplier grocery = supplier("Tạp hóa Sài Gòn", "028-0000-0102", "order@taphoasg.local");

        return List.of(
                new Food("TP001", "Sữa tươi 1L", 50, new BigDecimal("32000"), food,
                        LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 15), dairy),
                new Food("TP002", "Bánh mì sandwich", 30, new BigDecimal("25000"), food,
                        LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20), grocery),
                new Food("TP003", "Mì gói Hảo Hảo", 200, new BigDecimal("4500"), food,
                        LocalDate.of(2026, 10, 1), LocalDate.of(2027, 4, 1), grocery),
                new Food("TP004", "Nước mắm Nam Ngư", 40, new BigDecimal("38000"), food,
                        LocalDate.of(2026, 6, 1), LocalDate.of(2028, 6, 1), grocery),
                new Food("TP005", "Sữa chua Vinamilk", 3, new BigDecimal("55000"), food,
                        LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 25), dairy),
                new Food("TP006", "Gạo ST25 5kg", 45, new BigDecimal("185000"), food,
                        LocalDate.of(2026, 11, 1), LocalDate.of(2027, 11, 1), grocery),
                new Food("TP007", "Dầu ăn 1L", 60, new BigDecimal("52000"), food,
                        LocalDate.of(2026, 9, 1), LocalDate.of(2028, 3, 1), grocery),
                new Food("TP008", "Cà phê hòa tan", 80, new BigDecimal("58000"), food,
                        LocalDate.of(2026, 8, 1), LocalDate.of(2028, 8, 1), grocery),
                new Food("TP009", "Phô mai lát", 18, new BigDecimal("72000"), food,
                        LocalDate.of(2026, 12, 1), LocalDate.of(2027, 6, 1), dairy),
                new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), crockery,
                        "Minh Long", LocalDate.of(2026, 11, 1)),
                new Crockery("SS002", "Đĩa sứ trắng", 40, new BigDecimal("65000"), crockery,
                        "Minh Long", LocalDate.of(2026, 11, 1)),
                new Crockery("SS003", "Ấm trà sứ", 8, new BigDecimal("320000"), crockery,
                        "Bát Tràng", LocalDate.of(2026, 10, 15)),
                new Crockery("SS004", "Cốc sứ in hoa", 100, new BigDecimal("15000"), crockery,
                        "Bát Tràng", LocalDate.of(2026, 10, 15)),
                new Crockery("SS005", "Bình hoa gốm", 14, new BigDecimal("210000"), crockery,
                        "Bát Tràng", LocalDate.of(2026, 10, 15)),
                new Crockery("SS006", "Tô sứ lớn", 35, new BigDecimal("78000"), crockery,
                        "Minh Long", LocalDate.of(2026, 11, 1)),
                new Crockery("SS007", "Chén nước chấm", 120, new BigDecimal("12000"), crockery,
                        "Minh Long", LocalDate.of(2026, 11, 1)),
                new Crockery("SS008", "Khay trà gốm", 22, new BigDecimal("165000"), crockery,
                        "Bát Tràng", LocalDate.of(2026, 10, 15)),
                new Electronics("DM001", "Nồi cơm điện", 10, new BigDecimal("1290000"), electronics, 12, 0.7),
                new Electronics("DM002", "Ấm siêu tốc", 15, new BigDecimal("450000"), electronics, 12, 1.8),
                new Electronics("DM003", "Quạt điện", 7, new BigDecimal("650000"), electronics, 24, 0.05),
                new Electronics("DM004", "Máy xay sinh tố", 25, new BigDecimal("890000"), electronics, 12, 0.6),
                new Electronics("DM005", "Bếp từ đơn", 12, new BigDecimal("1150000"), electronics, 24, 2.0),
                new Electronics("DM006", "Lò vi sóng", 9, new BigDecimal("1990000"), electronics, 24, 0.8),
                new Electronics("DM007", "Bàn ủi hơi nước", 30, new BigDecimal("520000"), electronics, 12, 1.6),
                new Electronics("DM008", "Máy sấy tóc", 28, new BigDecimal("390000"), electronics, 12, 1.2));
    }

    private void seedUser(String username, String password, Role role) {
        if (appUserRepository.findByUsername(username).isEmpty()) {
            appUserRepository.save(new AppUser(username, passwordEncoder.encode(password), role));
        }
    }

    private Category category(String name) {
        return categoryRepository.findByName(name)
                .orElseGet(() -> categoryRepository.save(new Category(name)));
    }

    private Supplier supplier(String name, String phone, String email) {
        return supplierRepository.findFirstByName(name)
                .orElseGet(() -> supplierRepository.save(new Supplier(name, phone, email)));
    }
}
