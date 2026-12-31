package com.minimarket.entity;

import com.minimarket.exception.InvalidFieldException;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import java.math.BigDecimal;
import java.time.LocalDate;

@Entity
@DiscriminatorValue("FOOD")
public class Food extends Product {

    @Column(name = "mfg_date")
    private LocalDate mfgDate;

    @Column(name = "exp_date")
    private LocalDate expDate;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "supplier_id")
    private Supplier supplier;

    protected Food() {
    }

    public Food(String code, String name, int quantity, BigDecimal price, Category category,
                LocalDate mfgDate, LocalDate expDate, Supplier supplier) {
        super(code, name, quantity, price, category);
        updateFood(mfgDate, expDate, supplier);
    }

    public void update(String name, int quantity, BigDecimal price, Category category,
                       LocalDate mfgDate, LocalDate expDate, Supplier supplier) {
        updateDetails(name, quantity, price, category);
        updateFood(mfgDate, expDate, supplier);
    }

    private void updateFood(LocalDate mfgDate, LocalDate expDate, Supplier supplier) {
        requireValidYear("mfgDate", mfgDate);
        requireValidYear("expDate", expDate);
        if (expDate == null) {
            throw new InvalidFieldException("expDate", "food.exp-date.required");
        }
        if (mfgDate != null && expDate.isBefore(mfgDate)) {
            throw new InvalidFieldException("expDate", "food.exp-date.before-mfg-date");
        }
        this.mfgDate = mfgDate;
        this.expDate = expDate;
        this.supplier = supplier;
    }

    public static Food probe(String name) {
        Food probe = new Food();
        probe.setName(name);
        return probe;
    }

    @Override
    public ProductType getType() {
        return ProductType.FOOD;
    }

    public LocalDate getMfgDate() {
        return mfgDate;
    }

    public LocalDate getExpDate() {
        return expDate;
    }

    public Supplier getSupplier() {
        return supplier;
    }
}
