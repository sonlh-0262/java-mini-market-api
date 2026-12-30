package com.minimarket.service;

import com.minimarket.config.VatProperties;
import com.minimarket.dto.ProductFilter;
import com.minimarket.dto.ProductListItem;
import com.minimarket.dto.ProductRequest;
import com.minimarket.dto.ProductResponse;
import com.minimarket.entity.Category;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductCodes;
import com.minimarket.entity.ProductType;
import com.minimarket.entity.Supplier;
import com.minimarket.exception.BusinessException;
import com.minimarket.exception.ConflictException;
import com.minimarket.exception.InvalidFieldException;
import com.minimarket.exception.NotFoundException;
import com.minimarket.exception.ProductNotFoundException;
import com.minimarket.repository.CategoryRepository;
import com.minimarket.repository.FoodRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.SupplierRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import java.util.Set;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProductService {

    public static final int MAX_PAGE_SIZE = 100;
    static final Set<String> SORT_FIELDS = Set.of("code", "name", "price", "quantity");

    private final ProductRepository productRepository;
    private final FoodRepository foodRepository;
    private final CategoryRepository categoryRepository;
    private final SupplierRepository supplierRepository;
    private final ApplicationEventPublisher events;
    private final Clock clock;
    private final VatProperties vat;

    public ProductService(ProductRepository productRepository, FoodRepository foodRepository,
                          CategoryRepository categoryRepository, SupplierRepository supplierRepository,
                          ApplicationEventPublisher events, Clock clock, VatProperties vat) {
        this.productRepository = productRepository;
        this.foodRepository = foodRepository;
        this.categoryRepository = categoryRepository;
        this.supplierRepository = supplierRepository;
        this.events = events;
        this.clock = clock;
        this.vat = vat;
    }

    public List<Product> findAll() {
        return productRepository.findAll();
    }

    public Product getByCode(String code) {
        return productRepository.findByNormalizedCode(code)
                .orElseThrow(() -> new ProductNotFoundException(code));
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> search(ProductFilter filter, Pageable pageable) {
        String keyword = filter.keyword() == null ? "" : filter.keyword().strip();
        Pageable safePageable = safePageable(pageable);
        Page<Product> products = filter.type() == null
                ? productRepository.findByNameContainingIgnoreCaseOrCodeContainingIgnoreCase(
                        keyword, keyword, safePageable)
                : productRepository.searchByType(entityClass(filter.type()), keyword, safePageable);
        return products.map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> findByCategory(Long categoryId, Pageable pageable) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new NotFoundException("category.not-found", categoryId.toString());
        }
        return productRepository.findByCategoryId(categoryId, safePageable(pageable)).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public Page<ProductResponse> findByQuantityLessThan(int threshold, Pageable pageable) {
        return productRepository.findByQuantityLessThan(threshold, safePageable(pageable)).map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public ProductResponse findById(Long id) {
        return toResponse(getById(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        String code = ProductCodes.normalize(request.code());
        if (productRepository.existsByCode(code)) {
            throw new ConflictException("product.code.duplicate", code);
        }
        Category category = category(request.categoryId());
        Product product = switch (request.type()) {
            case FOOD -> new Food(code, request.name(), request.quantity(), request.price(), category,
                    request.mfgDate(), request.expDate(), supplier(request.supplierId()));
            case CROCKERY -> new Crockery(code, request.name(), request.quantity(), request.price(), category,
                    request.producer(), request.importDate());
            case ELECTRONICS -> new Electronics(code, request.name(), request.quantity(), request.price(), category,
                    request.warrantyMonths(), request.powerKw());
        };
        return toResponse(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request, long expectedVersion) {
        Product product = getById(id);
        if (product.getVersion() != expectedVersion) {
            throw new ObjectOptimisticLockingFailureException(Product.class, id);
        }
        if (!product.getCode().equals(ProductCodes.normalize(request.code()))) {
            throw new ConflictException("product.code.immutable", product.getCode());
        }
        if (product.getType() != request.type()) {
            throw new ConflictException("product.type.immutable", product.getCode());
        }
        int previousQuantity = product.getQuantity();
        Category category = category(request.categoryId());
        switch (request.type()) {
            case FOOD -> ((Food) product).update(request.name(), request.quantity(), request.price(), category,
                    request.mfgDate(), request.expDate(), supplier(request.supplierId()));
            case CROCKERY -> ((Crockery) product).update(request.name(), request.quantity(), request.price(), category,
                    request.producer(), request.importDate());
            case ELECTRONICS -> ((Electronics) product).update(request.name(), request.quantity(), request.price(),
                    category, request.warrantyMonths(), request.powerKw());
        }
        Product saved = productRepository.saveAndFlush(product);
        if (saved.getQuantity() != previousQuantity) {
            events.publishEvent(new QuantityChangedEvent(saved.getCode(), saved.getQuantity()));
        }
        return toResponse(saved);
    }

    @Transactional
    public void delete(Long id) {
        if (productRepository.removeById(id) == 0) {
            throw new ProductNotFoundException(id);
        }
    }

    @Transactional
    public void delete(Long id, long expectedVersion) {
        if (productRepository.removeByIdAndVersion(id, expectedVersion) == 0) {
            throw new ObjectOptimisticLockingFailureException(Product.class, id);
        }
    }

    public Page<Product> listByType(ProductType type, int page, int size, String sortField, Sort.Direction direction) {
        return productRepository.findByEntityType(entityClass(type), pageRequest(page, size, sortField, direction));
    }

    public Page<Food> searchFoods(String name, int page, int size, String sortField, Sort.Direction direction) {
        ExampleMatcher matcher = ExampleMatcher.matching()
                .withIgnoreNullValues()
                .withIgnorePaths("quantity", "version")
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

    private ProductResponse toResponse(Product product) {
        return ProductResponse.from(product, vat.rateFor(product.getType()));
    }

    public Product getById(Long id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new ProductNotFoundException(id));
    }

    private Category category(Long id) {
        return categoryRepository.findById(id)
                .orElseThrow(() -> new InvalidFieldException("categoryId", "category.not-found", id.toString()));
    }

    private Supplier supplier(Long id) {
        return id == null ? null : supplierRepository.findById(id)
                .orElseThrow(() -> new InvalidFieldException("supplierId", "supplier.not-found", id.toString()));
    }

    private static Pageable safePageable(Pageable pageable) {
        List<Sort.Order> orders = pageable.getSort().stream()
                .map(order -> sortOrder(order.getProperty(), order.getDirection()))
                .toList();
        PageRequest safePageable = PageRequest.of(pageable.getPageNumber(),
                Math.min(pageable.getPageSize(), MAX_PAGE_SIZE), Sort.by(orders).and(Sort.by("id")));
        if (safePageable.getOffset() > Integer.MAX_VALUE) {
            throw new InvalidFieldException("page", "product.page.invalid");
        }
        return safePageable;
    }

    private static PageRequest pageRequest(int page, int size, String sortField, Sort.Direction direction) {
        Sort sort = Sort.by(sortOrder(sortField, direction)).and(Sort.by("id"));
        return PageRequest.of(page, Math.min(size, MAX_PAGE_SIZE), sort);
    }

    private static Sort.Order sortOrder(String field, Sort.Direction direction) {
        if (field == null || !SORT_FIELDS.contains(field)) {
            throw new InvalidFieldException("sort", "product.sort.invalid", field);
        }
        return new Sort.Order(direction, field);
    }

    static Class<? extends Product> entityClass(ProductType type) {
        return switch (type) {
            case FOOD -> Food.class;
            case CROCKERY -> Crockery.class;
            case ELECTRONICS -> Electronics.class;
        };
    }
}
