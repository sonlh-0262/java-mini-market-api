package com.minimarket.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.BusinessException;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ProductServiceTest {

    @Autowired
    private ProductService productService;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @BeforeEach
    void setUp() {
        M2Fixture.load(productRepository, categoryRepository, supplierRepository);
    }

    @Test
    void foodPagesAreSortedByPriceDescWithoutDuplicates() {
        List<Product> all = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            Page<Product> result = productService.listByType(ProductType.FOOD, page, 2, "price", Sort.Direction.DESC);
            assertEquals(5, result.getTotalElements());
            assertEquals(3, result.getTotalPages());
            all.addAll(result.getContent());
        }

        assertEquals(List.of("TP005", "TP004", "TP001", "TP002", "TP003"),
                all.stream().map(Product::getCode).toList());
        assertTrue(all.stream().allMatch(p -> p.getType() == ProductType.FOOD));
        for (int i = 1; i < all.size(); i++) {
            assertTrue(all.get(i - 1).getPrice().compareTo(all.get(i).getPrice()) >= 0);
        }
    }

    @Test
    void lastFoodPageHasOneProduct() {
        Page<Product> last = productService.listByType(ProductType.FOOD, 2, 2, "price", Sort.Direction.DESC);

        assertEquals(1, last.getNumberOfElements());
        assertFalse(last.hasNext());
    }

    @Test
    void listByTypeReturnsOnlyRequestedType() {
        Page<Product> electronics = productService.listByType(ProductType.ELECTRONICS, 0, 10, "price", Sort.Direction.ASC);

        assertEquals(List.of("DM002", "DM003", "DM001"), electronics.map(Product::getCode).getContent());
    }

    @Test
    void searchFoodsReturnsOnlyFoodWithMatchingName() {
        Category tableware = categoryRepository.save(new Category("Đồ dùng"));
        productRepository.save(new Crockery("SS099", "Bình đựng sữa", 5, new BigDecimal("90000"), tableware,
                "Minh Long", null));

        Page<Food> result = productService.searchFoods("SỮA", 0, 10, "price", Sort.Direction.DESC);

        assertEquals(List.of("TP005", "TP001"), result.map(Product::getCode).getContent());
        assertTrue(result.getContent().stream().allMatch(f -> f.getType() == ProductType.FOOD));
    }

    @Test
    void searchFoodsWithNullNameDoesNotFilterByName() {
        Page<Food> result = productService.searchFoods(null, 0, 10, "price", Sort.Direction.ASC);

        assertEquals(5, result.getTotalElements());
        assertEquals(List.of("TP003", "TP002", "TP001", "TP004", "TP005"),
                result.map(Product::getCode).getContent());
    }

    @Test
    void searchFoodsFindsFoodAfterItWasChanged() {
        Long foodCategoryId = productRepository.findByCode("TP001").orElseThrow().getCategory().getId();
        productService.increasePrice(foodCategoryId, 10);

        Page<Food> result = productService.searchFoods("sữa", 0, 10, "price", Sort.Direction.DESC);

        assertEquals(List.of("TP005", "TP001"), result.map(Product::getCode).getContent());
    }

    @Test
    void searchFoodsPagesAreStableAcrossPages() {
        List<Food> all = new ArrayList<>();
        for (int page = 0; page < 3; page++) {
            Page<Food> result = productService.searchFoods(null, page, 2, "price", Sort.Direction.DESC);
            assertEquals(5, result.getTotalElements());
            assertEquals(3, result.getTotalPages());
            all.addAll(result.getContent());
        }

        assertEquals(List.of("TP005", "TP004", "TP001", "TP002", "TP003"),
                all.stream().map(Product::getCode).toList());
    }

    @Test
    void searchFoodsCapsPageSize() {
        Page<Food> result = productService.searchFoods(null, 0, 1000, "price", Sort.Direction.DESC);

        assertEquals(ProductService.MAX_PAGE_SIZE, result.getSize());
        assertEquals(5, result.getNumberOfElements());
    }

    @Test
    void searchFoodsWithoutMatchReturnsEmptyPage() {
        Page<Food> result = productService.searchFoods("không có", 0, 10, "price", Sort.Direction.DESC);

        assertTrue(result.isEmpty());
        assertEquals(0, result.getTotalElements());
    }

    @Test
    void getByCodeStripsSpacesAndIgnoresCase() {
        assertEquals("TP001", productService.getByCode(" tp001 ").getCode());
        assertEquals("TP001", productService.getByCode("TP001\t").getCode());
    }

    @Test
    void getByCodeWithUnknownOrNullCodeThrowsNotFound() {
        assertEquals("product.not-found",
                assertThrows(BusinessException.class, () -> productService.getByCode(" XX999 ")).getKey());
        assertEquals("product.not-found",
                assertThrows(BusinessException.class, () -> productService.getByCode(null)).getKey());
    }

    @Test
    void listByTypeCapsPageSize() {
        Page<Product> result = productService.listByType(ProductType.FOOD, 0, 1000, "price", Sort.Direction.ASC);

        assertEquals(ProductService.MAX_PAGE_SIZE, result.getSize());
        assertEquals(5, result.getNumberOfElements());
    }

    @Test
    void sortFieldOutsideWhitelistIsRejected() {
        BusinessException byType = assertThrows(BusinessException.class,
                () -> productService.listByType(ProductType.FOOD, 0, 2, "supplier", Sort.Direction.ASC));
        BusinessException foods = assertThrows(BusinessException.class,
                () -> productService.searchFoods(null, 0, 2, "expDate; drop", Sort.Direction.ASC));
        BusinessException missing = assertThrows(BusinessException.class,
                () -> productService.listByType(ProductType.FOOD, 0, 2, null, Sort.Direction.ASC));

        assertEquals("product.sort.invalid", byType.getKey());
        assertEquals("product.sort.invalid", foods.getKey());
        assertEquals("product.sort.invalid", missing.getKey());
    }
}
