package com.minimarket.fixtures;

import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.Supplier;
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
import org.springframework.stereotype.Component;

@Component
@Profile("dev")
public class DevDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevDataSeeder.class);

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;

    public DevDataSeeder(ProductRepository productRepository, CategoryRepository categoryRepository,
                         SupplierRepository supplierRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
    }

    @Override
    public void run(String... args) {
        productRepository.saveAll(sampleProducts().stream()
                .filter(product -> !productRepository.existsByCode(product.getCode()))
                .toList());
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onReady() {
        log.info("Mini Market API sẵn sàng, có {} sản phẩm", productRepository.count());
    }

    private List<Product> sampleProducts() {
        return List.of(
                new Food("TP001", "Sữa tươi Vinamilk", 12, new BigDecimal("32000"), category("Thực phẩm"),
                        LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 15), supplier()),
                new Crockery("SS001", "Bát sứ Minh Long", 60, new BigDecimal("45000"), category("Đồ sứ"),
                        "Minh Long", LocalDate.of(2026, 11, 1)),
                new Electronics("DM001", "Nồi cơm điện", 2, new BigDecimal("1290000"), category("Điện máy"),
                        12, 0.7));
    }

    private Category category(String name) {
        return categoryRepository.findByName(name)
                .orElseGet(() -> categoryRepository.save(new Category(name)));
    }

    private Supplier supplier() {
        return supplierRepository.findFirstByName("Sữa Việt").orElseGet(() ->
                supplierRepository.save(new Supplier("Sữa Việt", "028-0000-0101", "sales@suaviet.local")));
    }
}
