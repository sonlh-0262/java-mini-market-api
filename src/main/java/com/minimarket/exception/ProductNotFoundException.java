package com.minimarket.exception;

public class ProductNotFoundException extends NotFoundException {

    private final Long productId;

    public ProductNotFoundException(Long productId) {
        super("product.id.not-found", String.valueOf(productId));
        this.productId = productId;
    }

    public Long getProductId() {
        return productId;
    }
}
