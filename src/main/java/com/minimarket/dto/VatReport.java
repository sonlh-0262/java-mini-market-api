package com.minimarket.dto;

import com.minimarket.entity.ProductType;
import java.math.BigDecimal;
import java.util.Map;

public record VatReport(Map<ProductType, BigDecimal> byType, BigDecimal total) {
}
