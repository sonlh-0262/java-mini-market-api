package com.minimarket.exception;

public class ProductNotFoundException extends NotFoundException {

    public ProductNotFoundException(Long productId) {
        super("product.id.not-found", String.valueOf(productId));
    }

    public ProductNotFoundException(String code) {
        super("product.not-found", code);
    }
}
