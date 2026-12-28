package com.minimarket.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.minimarket.entity.Crockery;
import com.minimarket.entity.Electronics;
import com.minimarket.entity.Food;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductType;
import java.math.BigDecimal;
import java.time.LocalDate;

public record ProductResponse(Long id, String code, String name, ProductType type, int quantity,
                              BigDecimal price, BigDecimal vatRate, Long categoryId,
                              LocalDate mfgDate, LocalDate expDate, Long supplierId,
                              String producer, LocalDate importDate, Integer warrantyMonths, Double powerKw,
                              @JsonIgnore long version) {

    public static ProductResponse from(Product product, BigDecimal vatRate) {
        Food food = product instanceof Food f ? f : null;
        Crockery crockery = product instanceof Crockery c ? c : null;
        Electronics electronics = product instanceof Electronics e ? e : null;
        return new ProductResponse(product.getId(), product.getCode(), product.getName(), product.getType(),
                product.getQuantity(), product.getPrice(), vatRate, product.getCategory().getId(),
                food == null ? null : food.getMfgDate(),
                food == null ? null : food.getExpDate(),
                food == null || food.getSupplier() == null ? null : food.getSupplier().getId(),
                crockery == null ? null : crockery.getProducer(),
                crockery == null ? null : crockery.getImportDate(),
                electronics == null ? null : electronics.getWarrantyMonths(),
                electronics == null ? null : electronics.getPowerKw(),
                product.getVersion());
    }
}
