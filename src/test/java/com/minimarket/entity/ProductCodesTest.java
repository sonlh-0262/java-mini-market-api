package com.minimarket.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.minimarket.exception.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ProductCodesTest {

    @Test
    void stripsAndUppercases() {
        assertEquals("TP090", ProductCodes.normalize(" tp090\t"));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void missingCodeIsRejected(String raw) {
        assertEquals("product.code.required",
                assertThrows(BusinessException.class, () -> ProductCodes.normalize(raw)).getKey());
    }

    @ParameterizedTest
    @ValueSource(strings = {"F001", "TP01", "TP0901", "XX001", "TP 090"})
    void wrongFormatIsRejected(String raw) {
        assertEquals("product.code.invalid",
                assertThrows(BusinessException.class, () -> ProductCodes.normalize(raw)).getKey());
    }
}
