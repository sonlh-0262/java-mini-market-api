package com.minimarket.entity;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Objects;

public class Product {

    private final String code;
    private final String name;
    private final ProductType type;
    private int quantity;
    private final BigDecimal price;

    public Product(String code, String name, ProductType type, int quantity, BigDecimal price) {
        Objects.requireNonNull(code, "Mã sản phẩm không được để trống");
        Objects.requireNonNull(name, "Tên sản phẩm không được để trống");
        Objects.requireNonNull(type, "Loại sản phẩm không được để trống");
        Objects.requireNonNull(price, "Đơn giá không được để trống");
        if (price.signum() <= 0) {
            throw new IllegalArgumentException("Đơn giá phải > 0");
        }
        this.code = normalizeCode(code);
        this.name = name;
        this.type = type;
        this.price = price;
        setQuantity(quantity);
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
            throw new IllegalArgumentException("Số lượng tồn phải >= 0");
        }
        this.quantity = quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }
}
