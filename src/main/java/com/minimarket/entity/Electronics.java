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
                       Integer warrantyMonths, Double powerKw) {
        super(code, name, quantity, price, category);
        updateElectronics(warrantyMonths, powerKw);
    }

    public void update(String name, int quantity, BigDecimal price, Category category,
                       Integer warrantyMonths, Double powerKw) {
        updateDetails(name, quantity, price, category);
        updateElectronics(warrantyMonths, powerKw);
    }

    private void updateElectronics(Integer warrantyMonths, Double powerKw) {
        if (warrantyMonths != null && warrantyMonths < 0) {
            throw new BusinessException("electronics.warranty.non-negative");
        }
        if (powerKw != null && (powerKw < 0 || !Double.isFinite(powerKw))) {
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
