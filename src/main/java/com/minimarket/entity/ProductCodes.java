package com.minimarket.entity;

import com.minimarket.exception.BusinessException;
import java.util.regex.Pattern;

public final class ProductCodes {

    private static final Pattern FORMAT = Pattern.compile("(TP|SS|DM)[0-9]{3}");

    private ProductCodes() {
    }

    public static String normalize(String raw) {
        String code = Product.normalizeCode(raw);
        if (code == null || code.isBlank()) {
            throw new BusinessException("product.code.required");
        }
        if (!FORMAT.matcher(code).matches()) {
            throw new BusinessException("product.code.invalid", code);
        }
        return code;
    }
}
