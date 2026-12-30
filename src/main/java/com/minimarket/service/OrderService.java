package com.minimarket.service;

import com.minimarket.dto.OrderResponse;
import com.minimarket.exception.NotFoundException;
import com.minimarket.repository.OrderRepository;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRepository orderRepository;

    public OrderService(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @PostAuthorize("returnObject.createdBy() == authentication.name or hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id) {
        return orderRepository.findById(id)
                .map(OrderResponse::from)
                .orElseThrow(() -> new NotFoundException("order.not-found", id.toString()));
    }
}
