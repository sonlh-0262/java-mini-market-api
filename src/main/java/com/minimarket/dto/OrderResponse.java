package com.minimarket.dto;

import com.minimarket.entity.Order;
import com.minimarket.entity.OrderItem;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record OrderResponse(Long id, String createdBy, Instant createdAt, List<Item> items, BigDecimal total) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getCreatedBy(), order.getCreatedAt(),
                order.getItems().stream().map(Item::from).toList(), order.getTotal());
    }

    public record Item(String productCode, int quantity, BigDecimal price, BigDecimal amount) {

        private static Item from(OrderItem item) {
            return new Item(item.getProduct().getCode(), item.getQuantity(), item.getPrice(), item.getAmount());
        }
    }
}
