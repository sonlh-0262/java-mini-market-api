package com.minimarket.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "stock_movements")
public class StockMovement {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 10)
    private StockMovementType type;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "product_id", updatable = false)
    private Product product;

    @Column(nullable = false, updatable = false)
    private int quantity;

    @Column(name = "created_by", nullable = false, updatable = false, length = 50)
    private String createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "supplier_invoice_no", updatable = false, length = 50)
    private String supplierInvoiceNo;

    protected StockMovement() {
    }

    private StockMovement(StockMovementType type, Product product, int quantity, String createdBy, Instant createdAt,
                          String supplierInvoiceNo) {
        this.type = type;
        this.product = product;
        this.quantity = quantity;
        this.createdBy = createdBy;
        this.createdAt = createdAt;
        this.supplierInvoiceNo = supplierInvoiceNo;
    }

    public static StockMovement in(Product product, int quantity, String createdBy, Instant createdAt,
                                   String supplierInvoiceNo) {
        return new StockMovement(StockMovementType.IN, product, quantity, createdBy, createdAt, supplierInvoiceNo);
    }

    public static StockMovement out(Product product, int quantity, String createdBy, Instant createdAt) {
        return new StockMovement(StockMovementType.OUT, product, quantity, createdBy, createdAt, null);
    }

    public StockMovementType getType() {
        return type;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantity() {
        return quantity;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getSupplierInvoiceNo() {
        return supplierInvoiceNo;
    }
}
