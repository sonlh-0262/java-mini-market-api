package com.minimarket.entity;

import com.minimarket.exception.BusinessException;
import java.math.BigDecimal;
import java.util.Locale;

public class Product {

    private final String code;
    private final String name;
    private final ProductType type;
    private int quantity;
    private final BigDecimal price;

    public Product(String code, String name, ProductType type, int quantity, BigDecimal price) {
        requireNonNull(code, "product.code.required");
        requireNonNull(name, "product.name.required");
        requireNonNull(type, "product.type.required");
        requireNonNull(price, "product.price.required");
        if (price.signum() <= 0) {
            throw new BusinessException("product.price.positive");
        }
        this.code = normalizeCode(code);
        this.name = name;
        this.type = type;
        this.price = price;
        setQuantity(quantity);
    }

    private static void requireNonNull(Object value, String key) {
        if (value == null) {
            throw new BusinessException(key);
        }
    }

    public static String normalizeCode(String code) {
        return code.strip().toUpperCase(Locale.ROOT);
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public ProductType getType() {
        return type;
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
}
