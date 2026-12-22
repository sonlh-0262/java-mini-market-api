package com.minimarket.entity;

import com.minimarket.exception.BusinessException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;

@Entity
@DiscriminatorValue("ELECTRONICS")
public class Electronics extends Product {

    @Column(name = "warranty_months")
    private Integer warrantyMonths;

    @Column(name = "power_kw")
    private Double powerKw;

    protected Electronics() {
    }

    public Electronics(String code, String name, int quantity, BigDecimal price, Category category,
                       int warrantyMonths, double powerKw) {
        super(code, name, quantity, price, category);
        if (warrantyMonths < 0) {
            throw new BusinessException("electronics.warranty.non-negative");
        }
        if (powerKw < 0) {
            throw new BusinessException("electronics.power.non-negative");
        }
        this.warrantyMonths = warrantyMonths;
        this.powerKw = powerKw;
    }

    @Override
    public ProductType getType() {
        return ProductType.ELECTRONICS;
    }

    @Override
    public BigDecimal vatRate() {
        return new BigDecimal("0.10");
    }

    public Integer getWarrantyMonths() {
        return warrantyMonths;
    }

    public Double getPowerKw() {
        return powerKw;
    }
}
