package com.minimarket.exception;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.minimarket.config.AppConfig;
import org.junit.jupiter.api.Test;

class ErrorMessageResolverTest {

    private final ErrorMessageResolver resolver = new ErrorMessageResolver(new AppConfig().messageSource());

    @Test
    void resolvesKeyWithArgumentsWithoutNumberGrouping() {
        var ex = new BusinessException("inventory.stock.insufficient", "DM001", 1290, 2000);

        assertEquals("Không đủ tồn kho DM001: còn 1290, yêu cầu 2000", resolver.resolve(ex));
    }

    @Test
    void resolvesKeyWithoutArguments() {
        assertEquals("Đơn giá phải > 0", resolver.resolve(new BusinessException("product.price.positive")));
    }

    @Test
    void resolvesNotFoundWithCode() {
        assertEquals("Không tìm thấy sản phẩm XX999",
                resolver.resolve(new BusinessException("product.not-found", "XX999")));
    }
}
