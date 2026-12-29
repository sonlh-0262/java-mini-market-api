package com.minimarket.service;

import com.minimarket.config.VatProperties;
import com.minimarket.dto.OrderItemRequest;
import com.minimarket.dto.OrderRequest;
import com.minimarket.dto.OrderResponse;
import com.minimarket.entity.Order;
import com.minimarket.entity.OrderItem;
import com.minimarket.entity.Product;
import com.minimarket.entity.StockMovement;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.InsufficientStockException;
import com.minimarket.exception.NotFoundException;
import com.minimarket.exception.ProductNotFoundException;
import com.minimarket.repository.OrderRepository;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final StockMovementRepository movementRepository;
    private final InventoryService inventoryService;
    private final AuditLogService auditLogService;
    private final ErrorMessageResolver messageResolver;
    private final VatProperties vat;
    private final Clock clock;

    public OrderService(OrderRepository orderRepository, ProductRepository productRepository,
                        StockMovementRepository movementRepository, InventoryService inventoryService,
                        AuditLogService auditLogService, ErrorMessageResolver messageResolver,
                        VatProperties vat, Clock clock) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.movementRepository = movementRepository;
        this.inventoryService = inventoryService;
        this.auditLogService = auditLogService;
        this.messageResolver = messageResolver;
        this.vat = vat;
        this.clock = clock;
    }

    @Transactional
    public OrderResponse placeOrder(OrderRequest request, String username) {
        Order order = new Order(username, clock.instant());
        try {
            addItems(order, request.items());
        } catch (InsufficientStockException ex) {
            recordFailure(username, ex);
            throw ex;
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

    private void recordFailure(String username, InsufficientStockException ex) {
        try {
            auditLogService.record("ORDER_FAILED", username + ": " + messageResolver.resolve(ex, Locale.ROOT));
        } catch (RuntimeException auditError) {
            log.error("Không ghi được nhật ký ORDER_FAILED", auditError);
        }
    }

    private void addItems(Order order, List<OrderItemRequest> items) {
        List<OrderItemRequest> sorted = items.stream()
                .sorted(Comparator.comparing(OrderItemRequest::productCode))
                .toList();
        for (OrderItemRequest item : sorted) {
            Product product = productRepository.findByCodeForUpdate(item.productCode())
                    .orElseThrow(() -> new ProductNotFoundException(item.productCode()));
            product.decreaseStock(item.quantity());
            BigDecimal amount = product.getPrice().multiply(BigDecimal.valueOf(item.quantity()));
            order.addItem(product, item.quantity(), product.getPrice(), vat.vatOf(product.getType(), amount));
            movementRepository.save(
                    StockMovement.out(product, item.quantity(), order.getCreatedBy(), order.getCreatedAt()));
        }
    }
}
