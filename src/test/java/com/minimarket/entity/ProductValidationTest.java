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
    void foodWithoutExpiryIsRejected() {
        assertKey("food.exp-date.required",
                () -> new Food("TP001", "Sữa", 1, price, category, mfg, null, null));
    }

    @Test
    void foodExpiryOnManufactureDateIsAccepted() {
        Food food = new Food("TP001", "Sữa", 1, price, category, mfg, mfg, null);

        assertEquals(mfg, food.getExpDate());
    }

    @Test
    void importDateOutsideDatabaseRangeIsRejected() {
        assertKey("product.date.year-range",
                () -> new Crockery("SS001", "Bát", 1, price, category, null, LocalDate.of(10000, 1, 1)));
    }

    @Test
    void electronicsNegativeWarrantyOrPowerIsRejected() {
        assertKey("electronics.warranty.non-negative",
                () -> new Electronics("DM001", "Nồi", 1, price, category, -1, 0.7));
        assertKey("electronics.power.non-negative",
                () -> new Electronics("DM001", "Nồi", 1, price, category, 12, -0.1));
    }

    @Test
    void blankCodeOrNameIsRejectedAfterNormalizing() {
        assertKey("product.code.required",
                () -> new Food("   ", "Sữa tươi Vinamilk", 12, price, category, null, null, null));
        assertKey("product.code.required",
                () -> new Food(null, "Sữa tươi Vinamilk", 12, price, category, null, null, null));
        assertKey("product.name.required",
                () -> new Food("TP001", " \t ", 12, price, category, null, null, null));
        assertKey("product.name.required",
                () -> new Food("TP001", null, 12, price, category, null, null, null));
    }

    @Test
    void codeIsStoredNormalized() {
        Food food = new Food(" tp001 ", "Sữa tươi Vinamilk", 12, price, category, null, mfg, null);

        assertEquals("TP001", food.getCode());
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
