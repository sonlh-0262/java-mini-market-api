package com.minimarket.entity;

import com.minimarket.exception.BusinessException;

public final class ProductCodes {

    public static final String FORMAT = "(TP|SS|DM)[0-9]{3}";

    private ProductCodes() {
    }

    public static String normalize(String raw) {
        String code = Product.normalizeCode(raw);
        if (code == null || code.isBlank()) {
            throw new BusinessException("product.code.required");
        }
        if (!code.matches(FORMAT)) {
            throw new BusinessException("product.code.invalid", code);
        }
        return code;
    }
}
