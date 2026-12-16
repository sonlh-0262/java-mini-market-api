package com.minimarket.service;

import com.minimarket.entity.Product;
import java.util.ArrayList;
import java.util.List;
import org.springframework.beans.factory.config.ConfigurableBeanFactory;
import org.springframework.context.annotation.Scope;
import org.springframework.stereotype.Component;

@Component
@Scope(ConfigurableBeanFactory.SCOPE_PROTOTYPE)
public class InventoryReport {

    private final List<String> lines = new ArrayList<>();

    public void addLine(Product product) {
        lines.add("%s | %s | %d".formatted(product.getCode(), product.getName(), product.getQuantity()));
    }

    public List<String> getLines() {
        return List.copyOf(lines);
    }
}
