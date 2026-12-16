package com.minimarket.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.entity.Category;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import com.minimarket.fixtures.M2Fixture;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.annotation.Transactional;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = TestDataLabConfig.class)
@Transactional
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private FoodRepository foodRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @PersistenceContext
    private EntityManager em;

    @BeforeEach
    void setUp() {
        M2Fixture.load(productRepository, categoryRepository, supplierRepository);
    }

    @Test
    void fixtureHasTwelveProducts() {
        assertEquals(12, productRepository.count());
        assertEquals(5, foodRepository.count());
        assertEquals(3, categoryRepository.count());
        assertEquals(2, supplierRepository.count());
    }

    @Test
    void saveFindUpdateDeleteFood() {
        Category drinks = categoryRepository.save(new Category("Đồ uống"));
        Long id = productRepository.save(new Food(" tp099 ", "Nước cam", 10, new BigDecimal("20000"), drinks,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null)).getId();
        em.flush();
        em.clear();

        Product found = productRepository.findById(id).orElseThrow();
        assertInstanceOf(Food.class, found);
        assertEquals(ProductType.FOOD, found.getType());
        assertEquals("TP099", found.getCode());

        found.setQuantity(25);
        em.flush();
        em.clear();
        assertEquals(25, productRepository.findById(id).orElseThrow().getQuantity());

        productRepository.deleteById(id);
        em.flush();
        assertFalse(productRepository.existsById(id));
        assertEquals(12, productRepository.count());
    }

    @Test
    void findByCodeIgnoreCaseReturnsProduct() {
        Product product = productRepository.findByCodeIgnoreCase("tp001").orElseThrow();

        assertEquals("TP001", product.getCode());
        assertEquals(ProductType.FOOD, product.getType());
    }

    @Test
    void existsByCodeChecksDuplicateCode() {
        assertTrue(productRepository.existsByCode("TP001"));
        assertFalse(productRepository.existsByCode("XX999"));
    }

    @Test
    void countByCategoryNameMatchesFoodRepositoryCount() {
        assertEquals(5, productRepository.countByCategoryName("Thực phẩm"));
        assertEquals(5, foodRepository.count());
    }

    @Test
    void findByNameContainingIgnoreCase() {
        assertEquals(Set.of("TP001", "TP005"),
                Set.copyOf(codes(productRepository.findByNameContainingIgnoreCase("sữa"))));
    }

    @Test
    void findByQuantityLessThanOrderedByQuantity() {
        assertEquals(List.of("DM001", "TP005", "DM003", "SS003"),
                codes(productRepository.findByQuantityLessThanOrderByQuantityAsc(10)));
    }

    @Test
    void findTop3ByPriceDesc() {
        List<Product> top3 = productRepository.findTop3ByOrderByPriceDesc();

        assertEquals(List.of("DM001", "DM003", "DM002"), codes(top3));
        for (int i = 1; i < top3.size(); i++) {
            assertTrue(top3.get(i - 1).getPrice().compareTo(top3.get(i).getPrice()) >= 0);
        }
    }

    @Test
    void findFoodExpiredBeforeDate() {
        assertEquals(Set.of("TP002", "TP005"),
                Set.copyOf(codes(foodRepository.findByExpDateBefore(LocalDate.of(2026, 12, 31)))));
    }

    @Test
    void sliceKnowsNextPageWithoutTotal() {
        Slice<Product> first = productRepository.findByNameContainingIgnoreCase("sữa",
                PageRequest.of(0, 1, Sort.by("code")));

        assertEquals(List.of("TP001"), codes(first.getContent()));
        assertTrue(first.hasNext());

        Slice<Product> second = productRepository.findByNameContainingIgnoreCase("sữa", first.nextPageable());
        assertEquals(List.of("TP005"), codes(second.getContent()));
        assertFalse(second.hasNext());
    }

    private static List<String> codes(List<? extends Product> products) {
        return products.stream().map(Product::getCode).toList();
    }
}
