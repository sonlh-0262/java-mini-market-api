import com.minimarket.config.AppConfig;
import com.minimarket.config.DataLabConfig;
import com.minimarket.dto.CategoryView;
import com.minimarket.dto.ProductListItem;
import com.minimarket.entity.Category;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.FoodRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.service.CategoryService;
import com.minimarket.service.InventoryService;
import com.minimarket.service.ProductExportService;
import com.minimarket.service.ProductService;
import jakarta.persistence.EntityManagerFactory;
import java.io.StringWriter;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Sort;
import org.springframework.orm.jpa.EntityManagerFactoryUtils;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

public class QueryEvidence {

    private static Statistics statistics;

    public static void main(String[] args) throws Exception {
        try (var ctx = new AnnotationConfigApplicationContext(AppConfig.class, DataLabConfig.class)) {
            ProductRepository products = ctx.getBean(ProductRepository.class);
            CategoryRepository categories = ctx.getBean(CategoryRepository.class);
            FoodRepository foods = ctx.getBean(FoodRepository.class);
            ProductService productService = ctx.getBean(ProductService.class);
            CategoryService categoryService = ctx.getBean(CategoryService.class);
            EntityManagerFactory emf = ctx.getBean(EntityManagerFactory.class);
            TransactionTemplate tx = new TransactionTemplate(ctx.getBean(PlatformTransactionManager.class));
            statistics = emf.unwrap(SessionFactory.class).getStatistics();

            section("A. Derived query (Bài 3)");
            step("findByCodeIgnoreCase(\"tp001\")");
            System.out.println(products.findByCodeIgnoreCase("tp001").map(QueryEvidence::row).orElse("-"));
            step("existsByCode(\"SS001\")");
            System.out.println(products.existsByCode("SS001"));
            step("countByCategoryName(\"Thực phẩm\")");
            System.out.println(products.countByCategoryName("Thực phẩm"));
            step("findByNameContainingIgnoreCase(\"sữa\")");
            products.findByNameContainingIgnoreCase("sữa").forEach(p -> System.out.println(row(p)));
            step("findByQuantityLessThanOrderByQuantityAsc(10)");
            products.findByQuantityLessThanOrderByQuantityAsc(10).forEach(p -> System.out.println(row(p)));
            step("findTop3ByOrderByPriceDesc()");
            products.findTop3ByOrderByPriceDesc().forEach(p -> System.out.println(row(p)));
            step("FoodRepository.findByExpDateBefore(2027-01-01)");
            foods.findByExpDateBefore(LocalDate.of(2027, 1, 1))
                    .forEach(f -> System.out.println(row(f) + " | exp=" + f.getExpDate()));

            section("B. Phân trang và sắp xếp");
            for (int page = 0; page < 3; page++) {
                int p = page;
                step("ProductService.listByType(FOOD, page=" + p + ", size=2, sort=price DESC, id)");
                Page<Product> result = measure(() -> productService.listByType(ProductType.FOOD, p, 2, "price",
                        Sort.Direction.DESC));
                printPage(result);
            }
            step("findByNameContainingIgnoreCase(\"sứ\", Slice page=0 size=2 sort=code)");
            Slice<Product> slice = measure(() -> products.findByNameContainingIgnoreCase("sứ",
                    PageRequest.of(0, 2, Sort.by("code"))));
            slice.forEach(p -> System.out.println(row(p)));
            System.out.println("slice: number=" + slice.getNumber() + " size=" + slice.getSize()
                    + " hasNext=" + slice.hasNext() + " | SQL=" + statistics.getPrepareStatementCount());
            Long electronicsId = categoryId(categories, "Điện máy");
            step("findByCategoryId(Điện máy, page=0 size=2 sort=price DESC)");
            printPage(measure(() -> products.findByCategoryId(electronicsId,
                    PageRequest.of(0, 2, Sort.by(Sort.Direction.DESC, "price")))));
            step("ProductExportService.exportCsv (keyset Window, 5 dòng mỗi lần)");
            StringWriter csv = new StringWriter();
            statistics.clear();
            ctx.getBean(ProductExportService.class).exportCsv(csv);
            System.out.print(csv);
            System.out.println("SQL=" + statistics.getPrepareStatementCount());

            section("C. @Query JPQL, native, @Modifying (Bài 4)");
            step("search(\"sứ\", page=0 size=3 sort=price ASC)  -- JPQL like %:keyword% trên tên SP hoặc tên danh mục");
            printPage(measure(() -> products.search("sứ", PageRequest.of(0, 3, Sort.by("price")))));
            step("search(\"điện\", page=0 size=3 sort=code)");
            printPage(measure(() -> products.search("điện", PageRequest.of(0, 3, Sort.by("code")))));
            for (int page = 0; page < 2; page++) {
                int p = page;
                step("findLowStockNative(threshold=10, page=" + p + " size=3)  -- native SQL + countQuery");
                printPage(measure(() -> products.findLowStockNative(10, PageRequest.of(p, 3))));
            }
            step("ProductService.increasePrice(Điện máy, +10%) trong transaction rồi rollback");
            tx.executeWithoutResult(status -> {
                System.out.println("trước: " + prices(products));
                int updated = productService.increasePrice(electronicsId, 10);
                System.out.println("số dòng cập nhật: " + updated);
                System.out.println("sau update (cùng transaction): " + prices(products));
                status.setRollbackOnly();
            });
            System.out.println("sau rollback: " + prices(products));

            section("D. Projection");
            step("findByQuantityLessThan(10)  -- interface projection ProductSummary");
            measure(() -> products.findByQuantityLessThan(10)).forEach(s -> System.out.println(
                    s.getCode() + " | " + s.getName() + " | " + s.getQuantity() + " | " + s.getPrice()));
            System.out.println("SQL=" + statistics.getPrepareStatementCount());
            step("InventoryService.stockReport()  -- constructor expression CategoryStockReport");
            ctx.getBean(InventoryService.class).stockReport().forEach(System.out::println);

            section("E. N+1: số câu SQL trước/sau (fixture m2-12: 12 sản phẩm, 3 danh mục)");
            List<ProductListItem> baseline = measure(productService::listWithCategory);
            long before = statistics.getPrepareStatementCount();
            summary("E1 Trước: ProductService.listWithCategory (lazy)", baseline.size(), before);
            List<ProductListItem> joinFetch = measure(() -> products.findAllJoinFetchCategory().stream()
                    .map(p -> new ProductListItem(p.getCode(), p.getName(), p.getCategory().getName())).toList());
            summary("E2 Sau: findAllJoinFetchCategory (JOIN FETCH)", joinFetch.size(),
                    statistics.getPrepareStatementCount());
            List<ProductListItem> graph = measure(productService::listWithCategoryGraph);
            summary("E3 Sau: listWithCategoryGraph (@EntityGraph)", graph.size(),
                    statistics.getPrepareStatementCount());
            List<ProductListItem> dto = measure(products::findAllListItems);
            summary("E4 Sau: findAllListItems (DTO projection)", dto.size(), statistics.getPrepareStatementCount());
            System.out.println("cùng dữ liệu: " + (sorted(baseline).equals(sorted(joinFetch))
                    && sorted(baseline).equals(sorted(graph)) && sorted(baseline).equals(dto)));

            List<CategoryView> lazyCategories = measure(categoryService::listWithProductCount);
            summary("E5 Trước: CategoryService.listWithProductCount (lazy collection)", lazyCategories.size(),
                    statistics.getPrepareStatementCount());
            List<CategoryView> fetchedCategories = measure(categoryService::listWithProductCountJoinFetch);
            summary("E6 Sau: listWithProductCountJoinFetch (left join fetch)", fetchedCategories.size(),
                    statistics.getPrepareStatementCount());
            List<CategoryView> batched = measure(() -> tx.execute(status -> {
                EntityManagerFactoryUtils.getTransactionalEntityManager(emf).unwrap(Session.class)
                        .setFetchBatchSize(16);
                return categories.findAll().stream()
                        .map(c -> new CategoryView(c.getName(), c.getProducts().size())).toList();
            }));
            summary("E7 Sau: batch fetching (fetch batch size 16)", batched.size(),
                    statistics.getPrepareStatementCount());
            lazyCategories.forEach(v -> System.out.println(v.name() + " | " + v.productCount()));

            step("E8 findByQuantityGreaterThan(-1) + @EntityGraph, page size 5 sort code");
            for (int page = 0; page < 3; page++) {
                int p = page;
                Page<Product> result = measure(() -> products.findByQuantityGreaterThan(-1,
                        PageRequest.of(p, 5, Sort.by("code"))));
                System.out.println("page " + p + ": " + result.getContent().stream()
                        .map(x -> x.getCode() + "/" + x.getCategory().getName()).toList()
                        + " | SQL=" + statistics.getPrepareStatementCount());
            }
        }
    }

    private static <T> T measure(Supplier<T> action) {
        statistics.clear();
        return action.get();
    }

    private static void section(String title) {
        System.out.println();
        System.out.println("==================== " + title + " ====================");
    }

    private static void step(String title) {
        System.out.println();
        System.out.println(">>> " + title);
    }

    private static void summary(String label, int rows, long statements) {
        System.out.println(">>> " + label + ": " + rows + " dòng, SQL=" + statements);
    }

    private static String row(Product p) {
        return p.getCode() + " | " + p.getType() + " | " + p.getName() + " | qty=" + p.getQuantity()
                + " | price=" + p.getPrice();
    }

    private static void printPage(Page<Product> page) {
        page.forEach(p -> System.out.println(row(p)));
        System.out.println("page: number=" + page.getNumber() + " size=" + page.getSize()
                + " totalElements=" + page.getTotalElements() + " totalPages=" + page.getTotalPages()
                + " | SQL=" + statistics.getPrepareStatementCount());
    }

    private static Long categoryId(CategoryRepository categories, String name) {
        return categories.findAll().stream().filter(c -> c.getName().equals(name)).map(Category::getId)
                .findFirst().orElseThrow();
    }

    private static List<String> prices(ProductRepository products) {
        return products.findByCategoryName("Điện máy").stream()
                .map(p -> p.getCode() + "=" + p.getPrice()).sorted().toList();
    }

    private static List<ProductListItem> sorted(List<ProductListItem> items) {
        return items.stream().sorted(java.util.Comparator.comparing(ProductListItem::code)).toList();
    }
}
