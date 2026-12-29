package com.minimarket.service;

import com.minimarket.dto.OrderItemRequest;
import com.minimarket.dto.OrderRequest;
import com.minimarket.dto.OrderResponse;
import com.minimarket.entity.Order;
import com.minimarket.entity.OrderItem;
import com.minimarket.entity.Product;
import com.minimarket.exception.NotFoundException;
import com.minimarket.exception.ProductNotFoundException;
import com.minimarket.repository.OrderRepository;
import com.minimarket.repository.ProductRepository;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final InventoryService inventoryService;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository,
                        InventoryService inventoryService, Clock clock) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.inventoryService = inventoryService;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse placeOrder(OrderRequest request, String username) {
        Order order = new Order(username, clock.instant());
        List<OrderItemRequest> items = request.items().stream()
                .sorted(Comparator.comparing(OrderItemRequest::productCode))
                .toList();
        for (OrderItemRequest item : items) {
            Product product = productRepository.findByCodeForUpdate(item.productCode())
                    .orElseThrow(() -> new ProductNotFoundException(item.productCode()));
            product.decreaseStock(item.quantity());
            order.addItem(product, item.quantity(), product.getPrice());
        }
        orderRepository.save(order);
        order.getItems().stream().map(OrderItem::getProduct).distinct().forEach(inventoryService::publishIfLow);
        return OrderResponse.from(order);
    }

    @PostAuthorize("returnObject.createdBy() == authentication.name or hasRole('ADMIN')")
    @Transactional(readOnly = true)
    public OrderResponse getOrder(Long id) {
        return orderRepository.findById(id)
                .map(OrderResponse::from)
                .orElseThrow(() -> new NotFoundException("order.not-found", id.toString()));
    }
}
