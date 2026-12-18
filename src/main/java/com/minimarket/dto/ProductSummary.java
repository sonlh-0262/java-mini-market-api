package com.minimarket.dto;

import java.math.BigDecimal;

public interface ProductSummary {

    String getCode();

    String getName();

    BigDecimal getPrice();

    int getQuantity();
}
