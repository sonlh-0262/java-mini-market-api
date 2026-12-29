package com.minimarket.repository;

import com.minimarket.dto.CategoryStockReport;
import com.minimarket.dto.ProductListItem;
import com.minimarket.dto.ProductSummary;
import com.minimarket.entity.Product;
import jakarta.persistence.LockModeType;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByCodeIgnoreCase(String code);

    Optional<Product> findByCode(String code);

    default Optional<Product> findByNormalizedCode(String code) {
        return code == null ? Optional.empty() : findByCode(Product.normalizeCode(code));
    }

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.code = :code")
    Optional<Product> findByCodeForUpdate(@Param("code") String code);

    boolean existsByCode(String code);

    long countByCategoryName(String categoryName);

    List<Product> findByNameContainingIgnoreCase(String keyword);

    List<Product> findByQuantityLessThanOrderByQuantityAsc(int threshold);

    List<Product> findTop3ByOrderByPriceDesc();

    @Query("select p from Product p where type(p) = :type")
    Page<Product> findByEntityType(@Param("type") Class<? extends Product> type, Pageable pageable);

    Slice<Product> findByNameContainingIgnoreCase(String keyword, Pageable pageable);

    Page<Product> findByNameContainingIgnoreCaseOrCodeContainingIgnoreCase(String name, String code, Pageable pageable);

    @Query("""
            select p from Product p
            where type(p) = :type
              and (locate(lower(:keyword), lower(p.name)) > 0 or locate(upper(:keyword), p.code) > 0)""")
    Page<Product> searchByType(@Param("type") Class<? extends Product> type, @Param("keyword") String keyword,
                               Pageable pageable);

    Window<Product> findFirst5ByOrderByIdAsc(ScrollPosition position);

    List<ProductSummary> findByQuantityLessThan(int threshold);

    Page<Product> findByQuantityLessThan(int threshold, Pageable pageable);

    @Query("""
            select new com.minimarket.dto.CategoryStockReport(
                c.name, count(p), sum(p.quantity), sum(p.price * p.quantity))
            from Product p join p.category c
            group by c.name
            order by c.name""")
    List<CategoryStockReport> stockReportByCategory();

    @Query("select p from Product p join fetch p.category")
    List<Product> findAllJoinFetchCategory();

    @EntityGraph(attributePaths = "category")
    @Query("select p from Product p")
    List<Product> findAllWithCategoryGraph();

    @Query("""
            select new com.minimarket.dto.ProductListItem(p.code, p.name, c.name)
            from Product p join p.category c
            order by p.code""")
    List<ProductListItem> findAllListItems();

    @EntityGraph(attributePaths = "category")
    Page<Product> findByQuantityGreaterThan(int min, Pageable pageable);

    List<Product> findByCategoryName(String name);

    Page<Product> findByCategoryId(Long categoryId, Pageable pageable);

    @Query("select p from Product p join p.category c "
            + "where p.name like %:keyword% or c.name like %:keyword%")
    Page<Product> search(@Param("keyword") String keyword, Pageable pageable);

    @Query(value = "select * from products where quantity < :threshold order by quantity",
            countQuery = "select count(*) from products where quantity < :threshold",
            nativeQuery = true)
    Page<Product> findLowStockNative(@Param("threshold") int threshold, Pageable pageable);

    @Modifying
    @Query("delete from Product p where p.id = :id")
    int removeById(@Param("id") Long id);

    @Modifying
    @Query("delete from Product p where p.id = :id and p.version = :version")
    int removeByIdAndVersion(@Param("id") Long id, @Param("version") long version);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p set p.price = p.price * :factor, p.version = p.version + 1
            where p.category.id = :categoryId""")
    int increasePrice(@Param("categoryId") Long categoryId, @Param("factor") BigDecimal factor);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p set p.quantity = p.quantity - :qty, p.version = p.version + 1
            where p.code = :code and p.quantity >= :qty""")
    int decreaseStock(@Param("code") String code, @Param("qty") int qty);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p set p.quantity = p.quantity - :qty, p.version = p.version + 1
            where p.id = :id and p.quantity >= :qty""")
    int decreaseStockById(@Param("id") Long id, @Param("qty") int qty);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p set p.quantity = p.quantity + :qty, p.version = p.version + 1
            where p.code = :code and p.quantity <= 2147483647 - :qty""")
    int increaseStock(@Param("code") String code, @Param("qty") int qty);

    @Modifying(clearAutomatically = true)
    @Query("""
            update Product p set p.quantity = p.quantity + :qty, p.version = p.version + 1
            where p.id = :id and p.quantity <= 2147483647 - :qty""")
    int increaseStockById(@Param("id") Long id, @Param("qty") int qty);
}
