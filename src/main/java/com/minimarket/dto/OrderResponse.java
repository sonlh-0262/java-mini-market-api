package com.minimarket.dto;

import com.minimarket.entity.Order;

public record OrderResponse(Long id, String createdBy) {

    public static OrderResponse from(Order order) {
        return new OrderResponse(order.getId(), order.getCreatedBy());
    }
}
