package com.minimarket.service;

import com.minimarket.dto.ProductListItem;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import com.minimarket.exception.BusinessException;
import com.minimarket.repository.FoodRepository;
import com.minimarket.repository.ProductRepository;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    static final int MAX_PAGE_SIZE = 100;
    static final Set<String> SORT_FIELDS = Set.of("code", "name", "price", "quantity");

    private final ProductRepository productRepository;
    private final FoodRepository foodRepository;

    public ProductService(ProductRepository productRepository, FoodRepository foodRepository) {
        this.productRepository = productRepository;
        this.foodRepository = foodRepository;
    }

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public Product getByCode(String code) {
        return productRepository.findByNormalizedCode(code)
                .orElseThrow(() -> new BusinessException("product.not-found", code));
    }

    public Page<Product> listByType(ProductType type, int page, int size, String sortField, Sort.Direction direction) {
        return productRepository.findByEntityType(entityClass(type), pageRequest(page, size, sortField, direction));
    }

    public Page<Food> searchFoods(String name, int page, int size, String sortField, Sort.Direction direction) {
        ExampleMatcher matcher = ExampleMatcher.matching()
                .withIgnoreNullValues()
                .withIgnorePaths("quantity")
                .withMatcher("name", m -> m.contains().ignoreCase());
        return foodRepository.findAll(Example.of(Food.probe(name), matcher),
                pageRequest(page, size, sortField, direction));
    }

    @Transactional(readOnly = true)
    public List<ProductListItem> listWithCategory() {
        return productRepository.findAll().stream()
                .map(p -> new ProductListItem(p.getCode(), p.getName(), p.getCategory().getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ProductListItem> listWithCategoryGraph() {
        return productRepository.findAllWithCategoryGraph().stream()
                .map(p -> new ProductListItem(p.getCode(), p.getName(), p.getCategory().getName()))
                .toList();
    }

    @Transactional
    public int increasePrice(Long categoryId, int percent) {
        if (percent <= -100) {
            throw new BusinessException("product.price.positive");
        }
        BigDecimal factor = BigDecimal.ONE.add(BigDecimal.valueOf(percent, 2));
        return productRepository.increasePrice(categoryId, factor);
    }

    private static PageRequest pageRequest(int page, int size, String sortField, Sort.Direction direction) {
        if (sortField == null || !SORT_FIELDS.contains(sortField)) {
            throw new BusinessException("product.sort.invalid", sortField);
        }
        Sort sort = Sort.by(direction, sortField).and(Sort.by("id"));
        return PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE), sort);
    }

    static Class<? extends Product> entityClass(ProductType type) {
        return switch (type) {
            case FOOD -> Food.class;
            case CROCKERY -> Crockery.class;
            case ELECTRONICS -> Electronics.class;
        };
    }
}
