package com.minimarket.dto;

import java.math.BigDecimal;

public record CategoryStockReport(String categoryName, Long productCount, Long totalQuantity,
                                  BigDecimal stockValue) {
}
