package com.minimarket.repository;

import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Repository;

@Repository
public class InMemoryProductRepository implements ProductRepository {

    private final Map<String, Product> store = new LinkedHashMap<>();

    public InMemoryProductRepository() {
        System.out.println("[InMemoryProductRepository] constructor");
    }

    @PostConstruct
    void loadSampleData() {
        save(new Product("TP001", "Sữa tươi Vinamilk", ProductType.FOOD, 12, new BigDecimal("32000")));
        save(new Product("SS001", "Bát sứ Minh Long", ProductType.CROCKERY, 60, new BigDecimal("45000")));
        save(new Product("DM001", "Nồi cơm điện", ProductType.ELECTRONICS, 2, new BigDecimal("1290000")));
        System.out.println("[InMemoryProductRepository] Đã nạp " + store.size() + " sản phẩm mẫu");
    }

    @PreDestroy
    void shutdown() {
        System.out.println("[InMemoryProductRepository] Đóng kho dữ liệu, " + store.size() + " sản phẩm");
    }

    @Override
    public List<Product> findAll() {
        return List.copyOf(store.values());
    }

    @Override
    public Optional<Product> findByCode(String code) {
        return Optional.ofNullable(store.get(Product.normalizeCode(code)));
    }

    @Override
    public Product save(Product product) {
        store.put(product.getCode(), product);
        return product;
    }
}
