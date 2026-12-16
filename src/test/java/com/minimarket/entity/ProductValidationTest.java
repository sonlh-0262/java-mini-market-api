package com.minimarket.entity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.minimarket.exception.BusinessException;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

class ProductValidationTest {

    private final Category category = new Category("Thực phẩm");
    private final BigDecimal price = new BigDecimal("32000");
    private final LocalDate mfg = LocalDate.parse("2026-12-01");

    @Test
    void foodExpiryBeforeManufactureIsRejected() {
        assertKey("food.exp-date.before-mfg-date",
                () -> new Food("TP001", "Sữa", 1, price, category, mfg, mfg.minusDays(1), null));
    }

    @Test
    void foodExpiryOnManufactureDateIsAccepted() {
        Food food = new Food("TP001", "Sữa", 1, price, category, mfg, mfg, null);

        assertEquals(mfg, food.getExpDate());
    }

    @Test
    void electronicsNegativeWarrantyOrPowerIsRejected() {
        assertKey("electronics.warranty.non-negative",
                () -> new Electronics("DM001", "Nồi", 1, price, category, -1, 0.7));
        assertKey("electronics.power.non-negative",
                () -> new Electronics("DM001", "Nồi", 1, price, category, 12, -0.1));
    }

    @Test
    void missingCategoryIsRejected() {
        assertKey("category.name.required", () -> new Category(null));
        assertKey("product.category.required",
                () -> new Electronics("DM001", "Nồi", 1, price, null, 12, 0.7));
    }

    private static void assertKey(String key, Executable action) {
        assertEquals(key, assertThrows(BusinessException.class, action).getKey());
    }
}
