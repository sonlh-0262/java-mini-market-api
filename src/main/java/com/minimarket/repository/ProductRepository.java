package com.minimarket.repository;

import com.minimarket.entity.Product;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.ScrollPosition;
import org.springframework.data.domain.Slice;
import org.springframework.data.domain.Window;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findByCodeIgnoreCase(String code);

    boolean existsByCode(String code);

    long countByCategoryName(String categoryName);

    List<Product> findByNameContainingIgnoreCase(String keyword);

    List<Product> findByQuantityLessThanOrderByQuantityAsc(int threshold);

    List<Product> findTop3ByOrderByPriceDesc();

    @Query("select p from Product p where type(p) = :type")
    Page<Product> findByEntityType(@Param("type") Class<? extends Product> type, Pageable pageable);

    Slice<Product> findByNameContainingIgnoreCase(String keyword, Pageable pageable);

    Window<Product> findFirst5ByOrderByIdAsc(ScrollPosition position);

    List<Product> findByCategoryName(String name);

    Page<Product> findByCategoryId(Long categoryId, Pageable pageable);
}
