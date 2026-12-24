package com.minimarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@DiscriminatorValue("CROCKERY")
public class Crockery extends Product {

    @Column(length = 100)
    private String producer;

    @Column(name = "import_date")
    private LocalDate importDate;

    protected Crockery() {
    }

    public Crockery(String code, String name, int quantity, BigDecimal price, Category category,
                    String producer, LocalDate importDate) {
        super(code, name, quantity, price, category);
        updateCrockery(producer, importDate);
    }

    public void update(String name, int quantity, BigDecimal price, Category category,
                       String producer, LocalDate importDate) {
        updateDetails(name, quantity, price, category);
        updateCrockery(producer, importDate);
    }

    private void updateCrockery(String producer, LocalDate importDate) {
        requireValidYear(importDate);
        this.producer = producer;
        this.importDate = importDate;
    }

    @Override
    public ProductType getType() {
        return ProductType.CROCKERY;
    }

    @Override
    public BigDecimal vatRate() {
        return new BigDecimal("0.10");
    }

    public String getProducer() {
        return producer;
    }

    public LocalDate getImportDate() {
        return importDate;
    }
}
