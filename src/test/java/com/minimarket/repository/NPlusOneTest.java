package com.minimarket.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.minimarket.config.TestDataLabConfig;
import com.minimarket.dto.CategoryView;
import com.minimarket.dto.ProductListItem;
import com.minimarket.entity.Category;
import com.minimarket.entity.Product;
import com.minimarket.fixtures.M2Fixture;
import com.minimarket.service.CategoryService;
import com.minimarket.service.ProductService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.EntityManagerFactory;
import jakarta.persistence.PersistenceContext;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.ComponentScan.Filter;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.data.repository.Repository;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = {TestDataLabConfig.class, ProductService.class, CategoryService.class,
        NPlusOneTest.CollectionPagingConfig.class})
class NPlusOneTest {

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private SupplierRepository supplierRepository;

    @Autowired
    private ProductService productService;

    @Autowired
    private CategoryService categoryService;

    @Autowired
    private CategoryPagingRepository categoryPagingRepository;

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @PersistenceContext
    private EntityManager entityManager;

    private TransactionTemplate tx;
    private Statistics statistics;
    private long categoryCount;
    private long lastStatements;

    @BeforeEach
    void setUp() {
        tx = new TransactionTemplate(transactionManager);
        M2Fixture.load(productRepository, categoryRepository, supplierRepository);
        statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        categoryCount = categoryRepository.count();
    }

    @AfterEach
    void tearDown() {
        tx.executeWithoutResult(status -> {
            productRepository.deleteAllInBatch();
            supplierRepository.deleteAll();
            supplierRepository.flush();
            categoryRepository.deleteAllInBatch();
        });
    }

    @Test
    void lazyProductListRunsOneQueryPlusOnePerCategory() {
        List<ProductListItem> items = measure(productService::listWithCategory);

        assertEquals(12, items.size());
        assertEquals(1 + categoryCount, lastStatements);
    }

    @Test
    void joinFetchEntityGraphAndProjectionNeedSingleStatement() {
        List<ProductListItem> lazy = sortedItems(measure(productService::listWithCategory));

        List<ProductListItem> joinFetch = sortedItems(measure(() -> productRepository.findAllJoinFetchCategory().stream()
                .map(p -> new ProductListItem(p.getCode(), p.getName(), p.getCategory().getName())).toList()));
        assertEquals(1, lastStatements);
        assertEquals(lazy, joinFetch);

        List<ProductListItem> graph = sortedItems(measure(productService::listWithCategoryGraph));
        assertEquals(1, lastStatements);
        assertEquals(lazy, graph);

        List<ProductListItem> projection = measure(productRepository::findAllListItems);
        assertEquals(1, lastStatements);
        assertEquals(lazy, projection);
    }

    @Test
    void entityGraphPagesAreStableWithoutNPlusOne() {
        Set<String> seen = new HashSet<>();
        long totalElements = 0;
        for (int page = 0; page < 3; page++) {
            int pageNumber = page;
            Page<Product> result = measure(() -> productRepository.findByQuantityGreaterThan(-1,
                    PageRequest.of(pageNumber, 5, Sort.by("code"))));
            assertTrue(lastStatements <= 2, "statements: " + lastStatements);
            totalElements = result.getTotalElements();
            result.getContent().forEach(p -> assertTrue(seen.add(p.getCode()), p.getCode()));
        }

        assertEquals(12, totalElements);
        assertEquals(12, seen.size());
    }

    @Test
    void lazyCategoryListRunsOneQueryPlusOnePerCategory() {
        List<CategoryView> views = measure(categoryService::listWithProductCount);

        assertEquals(3, views.size());
        assertEquals(1 + categoryCount, lastStatements);
    }

    @Test
    void joinFetchCategoryListNeedsSingleStatement() {
        List<CategoryView> lazy = sortedViews(measure(categoryService::listWithProductCount));

        List<CategoryView> fetched = sortedViews(measure(categoryService::listWithProductCountJoinFetch));

        assertEquals(1, lastStatements);
        assertEquals(lazy, fetched);
    }

    @Test
    void batchFetchingLoadsAllCollectionsInSecondStatement() {
        List<CategoryView> lazy = sortedViews(measure(categoryService::listWithProductCount));

        List<CategoryView> batched = sortedViews(measure(() -> {
            entityManager.unwrap(Session.class).setFetchBatchSize(16);
            return categoryService.listWithProductCount();
        }));

        assertEquals(2, lastStatements);
        assertEquals(lazy, batched);
    }

    @Test
    void collectionFetchWithPageableIsPagedInDatabase() {
        long productCount = productRepository.count();
        Set<String> seen = new HashSet<>();
        int productsInPages = 0;
        long totalElements = 0;
        for (int page = 0; page < 2; page++) {
            int pageNumber = page;
            Page<Category> result = measure(() -> categoryPagingRepository.findAllWithProducts(
                    PageRequest.of(pageNumber, 2, Sort.by("name"))));
            int productsInPage = result.getContent().stream().mapToInt(c -> c.getProducts().size()).sum();
            assertEquals(result.getContent().size() + productsInPage, statistics.getEntityLoadCount());
            totalElements = result.getTotalElements();
            productsInPages += productsInPage;
            result.getContent().forEach(c -> assertTrue(seen.add(c.getName()), c.getName()));
        }

        assertEquals(categoryCount, totalElements);
        assertEquals(categoryCount, seen.size());
        assertEquals(productCount, productsInPages);
    }

    private <T> T measure(Supplier<T> action) {
        statistics.clear();
        T result = tx.execute(status -> action.get());
        lastStatements = statistics.getPrepareStatementCount();
        return result;
    }

    private static List<ProductListItem> sortedItems(List<ProductListItem> items) {
        return items.stream().sorted(Comparator.comparing(ProductListItem::code)).toList();
    }

    private static List<CategoryView> sortedViews(List<CategoryView> views) {
        return views.stream().sorted(Comparator.comparing(CategoryView::name)).toList();
    }

    interface CategoryPagingRepository extends Repository<Category, Long> {

        @Query(value = "select c from Category c left join fetch c.products",
                countQuery = "select count(c) from Category c")
        Page<Category> findAllWithProducts(Pageable pageable);
    }

    @EnableJpaRepositories(considerNestedRepositories = true,
            includeFilters = @Filter(type = FilterType.ASSIGNABLE_TYPE, classes = CategoryPagingRepository.class))
    static class CollectionPagingConfig {
    }
}
