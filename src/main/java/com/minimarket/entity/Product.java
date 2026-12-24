package com.minimarket.entity;

import com.minimarket.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Locale;

@Entity
@Table(name = "products")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "type")
public abstract class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, updatable = false, length = 20)
    private String code;

    @Column(nullable = false, length = 100)
    private String name;

    private int quantity;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal price;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "category_id")
    private Category category;

    @Version
    private long version;

    protected Product() {
    }

    protected Product(String code, String name, int quantity, BigDecimal price, Category category) {
        String normalizedCode = normalizeCode(code);
        requireText(normalizedCode, "product.code.required");
        this.code = normalizedCode;
        updateDetails(name, quantity, price, category);
    }

    void updateDetails(String name, int quantity, BigDecimal price, Category category) {
        requireText(name, "product.name.required");
        requireNonNull(price, "product.price.required");
        requireNonNull(category, "product.category.required");
        if (price.signum() <= 0) {
            throw new BusinessException("product.price.positive");
        }
        this.name = name;
        this.price = price;
        this.category = category;
        setQuantity(quantity);
    }

    private static void requireNonNull(Object value, String key) {
        if (value == null) {
            throw new BusinessException(key);
        }
    }

    private static void requireText(String value, String key) {
        if (value == null || value.isBlank()) {
            throw new BusinessException(key);
        }
    }

    static void requireValidYear(LocalDate date) {
        if (date != null && (date.getYear() < 1000 || date.getYear() > 9999)) {
            throw new BusinessException("product.date.year-range");
        }
    }

    public static String normalizeCode(String code) {
        return code == null ? null : code.strip().toUpperCase(Locale.ROOT);
    }

    public abstract ProductType getType();

    public abstract BigDecimal vatRate();

    public BigDecimal vatAmount() {
        return price.multiply(BigDecimal.valueOf(quantity)).multiply(vatRate());
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    void setName(String name) {
        this.name = name;
    }

    public int getQuantity() {
        return quantity;
    }

    public void setQuantity(int quantity) {
        if (quantity < 0) {
            throw new BusinessException("product.quantity.non-negative");
        }
        this.quantity = quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public Category getCategory() {
        return category;
    }

    void setCategory(Category category) {
        this.category = category;
    }

    public long getVersion() {
        return version;
    }
}
