package com.minimarket.dto;

import com.minimarket.entity.ProductType;
import org.springframework.web.bind.annotation.BindParam;

public record ProductFilter(ProductType type, @BindParam("q") String keyword) {
}
