package com.minimarket.web.admin;

import com.minimarket.dto.ProductRequest;
import com.minimarket.dto.ProductResponse;
import com.minimarket.entity.Product;
import com.minimarket.entity.ProductCodes;
import com.minimarket.entity.ProductType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

public class ProductForm {

    private Long id;

    private long version;

    @NotBlank
    @Pattern(regexp = ProductCodes.FORMAT)
    private String code;

    @NotBlank
    @Size(max = 100)
    private String name;

    @NotNull
    private ProductType type;

    @NotNull
    private Long categoryId;

    @NotNull
    @PositiveOrZero
    private Integer quantity;

    @NotNull
    @Positive
    @Digits(integer = 10, fraction = 2)
    private BigDecimal price;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate mfgDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate expDate;

    private Long supplierId;

    @Size(max = 100)
    private String producer;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate importDate;

    @PositiveOrZero
    private Integer warrantyMonths;

    @PositiveOrZero
    private Double powerKw;

    public static ProductForm from(ProductResponse product) {
        ProductForm form = new ProductForm();
        form.id = product.id();
        form.version = product.version();
        form.code = product.code();
        form.name = product.name();
        form.type = product.type();
        form.categoryId = product.categoryId();
        form.quantity = product.quantity();
        form.price = product.price();
        form.mfgDate = product.mfgDate();
        form.expDate = product.expDate();
        form.supplierId = product.supplierId();
        form.producer = product.producer();
        form.importDate = product.importDate();
        form.warrantyMonths = product.warrantyMonths();
        form.powerKw = product.powerKw();
        return form;
    }

    public ProductRequest toRequest() {
        return new ProductRequest(code, name, type, quantity, price, categoryId, mfgDate, expDate, supplierId,
                producer, importDate, warrantyMonths, powerKw);
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public long getVersion() {
        return version;
    }

    public void setVersion(long version) {
        this.version = version;
    }

    public String getCode() {
        return code;
    }

    public void setCode(String code) {
        this.code = Product.normalizeCode(code);
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public ProductType getType() {
        return type;
    }

    public void setType(ProductType type) {
        this.type = type;
    }

    public Long getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(Long categoryId) {
        this.categoryId = categoryId;
    }

    public Integer getQuantity() {
        return quantity;
    }

    public void setQuantity(Integer quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public LocalDate getMfgDate() {
        return mfgDate;
    }

    public void setMfgDate(LocalDate mfgDate) {
        this.mfgDate = mfgDate;
    }

    public LocalDate getExpDate() {
        return expDate;
    }

    public void setExpDate(LocalDate expDate) {
        this.expDate = expDate;
    }

    public Long getSupplierId() {
        return supplierId;
    }

    public void setSupplierId(Long supplierId) {
        this.supplierId = supplierId;
    }

    public String getProducer() {
        return producer;
    }

    public void setProducer(String producer) {
        this.producer = producer;
    }

    public LocalDate getImportDate() {
        return importDate;
    }

    public void setImportDate(LocalDate importDate) {
        this.importDate = importDate;
    }

    public Integer getWarrantyMonths() {
        return warrantyMonths;
    }

    public void setWarrantyMonths(Integer warrantyMonths) {
        this.warrantyMonths = warrantyMonths;
    }

    public Double getPowerKw() {
        return powerKw;
    }

    public void setPowerKw(Double powerKw) {
        this.powerKw = powerKw;
    }
}
