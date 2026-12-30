package com.minimarket.service;

import com.minimarket.aspect.Audited;
import com.minimarket.config.StockProperties;
import com.minimarket.dto.CategoryStockReport;
import com.minimarket.dto.StockChange;
import com.minimarket.dto.StockOutRequest;
import com.minimarket.entity.Product;
import com.minimarket.entity.StockMovement;
import com.minimarket.exception.BusinessException;
import com.minimarket.exception.ConflictException;
import com.minimarket.exception.InsufficientStockException;
import com.minimarket.exception.InvalidInvoiceException;
import com.minimarket.exception.ProductNotFoundException;
import com.minimarket.repository.ProductRepository;
import com.minimarket.repository.StockMovementRepository;
import java.time.Clock;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class InventoryService {

    private final ProductRepository productRepository;
    private final ProductService productService;
    private final ApplicationEventPublisher events;
    private final StockProperties stockProperties;
    private final StockAlertNotifier notifier;
    private final StockMovementRepository movementRepository;
    private final InvoiceVerifier invoiceVerifier;
    private final Clock clock;

    public InventoryService(ProductRepository productRepository,
                            ProductService productService,
                            ApplicationEventPublisher events,
                            StockProperties stockProperties,
                            StockAlertNotifier notifier,
                            StockMovementRepository movementRepository,
                            InvoiceVerifier invoiceVerifier,
                            Clock clock) {
        this.productRepository = productRepository;
        this.productService = productService;
        this.events = events;
        this.stockProperties = stockProperties;
        this.notifier = notifier;
        this.movementRepository = movementRepository;
        this.invoiceVerifier = invoiceVerifier;
        this.clock = clock;
    }

    @Audited(action = "IMPORT")
    @Transactional
    public StockChange importStock(String code, int qty) {
        requirePositive(qty, "inventory.import.qty-positive");
        int updated = productRepository.increaseStock(Product.normalizeCode(code), qty);
        return imported(updated, productService.getByCode(code), qty);
    }

    @Audited(action = "IMPORT")
    @Transactional
    public StockChange stockIn(Long productId, int qty, String username) {
        return receive(productId, qty, username, null);
    }

    @Audited(action = "IMPORT")
    @Transactional(rollbackFor = InvalidInvoiceException.class)
    public StockChange stockInWithInvoice(Long productId, int qty, String username, String invoiceNo)
            throws InvalidInvoiceException {
        StockChange change = receive(productId, qty, username, invoiceNo);
        invoiceVerifier.verify(invoiceNo);
        return change;
    }

    @Audited(action = "EXPORT")
    @Transactional
    public StockChange exportStock(String code, int qty) {
        requirePositive(qty, "inventory.export.qty-positive");
        int updated = productRepository.decreaseStock(Product.normalizeCode(code), qty);
        return exported(updated, productService.getByCode(code), qty);
    }

    @Audited(action = "EXPORT")
    @Transactional
    public StockChange stockOut(Long productId, int qty, String username) {
        Product product = lockProduct(productId);
        product.decreaseStock(qty);
        movementRepository.save(StockMovement.out(product, qty, username, clock.instant()));
        publishIfLow(product);
        return new StockChange(product.getCode(), product.getQuantity() + qty, product.getQuantity());
    }

    @Transactional
    public void stockOutBatch(List<StockOutRequest> items, String username) {
        items.stream()
                .sorted(Comparator.comparing(StockOutRequest::productId))
                .forEach(item -> this.stockOut(item.productId(), item.quantity(), username));
    }

    public void publishIfLow(Product product) {
        if (product.getQuantity() < stockProperties.lowThreshold()) {
            events.publishEvent(new LowStockEvent(product));
        }
    }

    @TransactionalEventListener
    public void sendLowStockAlert(LowStockEvent event) {
        notifier.notifyLowStock(event.product());
    }

    public List<Product> findLowStockProducts() {
        return productRepository.findByQuantityLessThanOrderByQuantityAsc(stockProperties.lowThreshold());
    }

    public List<String> stockReport() {
        return productRepository.stockReportByCategory().stream()
                .map(InventoryService::formatLine)
                .toList();
    }

    private StockChange receive(Long productId, int qty, String username, String invoiceNo) {
        Product product = lockProduct(productId);
        product.increaseStock(qty);
        movementRepository.save(StockMovement.in(product, qty, username, clock.instant(), invoiceNo));
        return new StockChange(product.getCode(), product.getQuantity() - qty, product.getQuantity());
    }

    private Product lockProduct(Long productId) {
        return productRepository.findByIdForUpdate(productId)
                .orElseThrow(() -> new ProductNotFoundException(productId));
    }

    private static void requirePositive(int qty, String messageKey) {
        if (qty <= 0) {
            throw new BusinessException(messageKey);
        }
    }

    private static StockChange imported(int updated, Product product, int qty) {
        if (updated == 0) {
            throw new ConflictException("inventory.stock.limit", product.getCode());
        }
        return new StockChange(product.getCode(), product.getQuantity() - qty, product.getQuantity());
    }

    private StockChange exported(int updated, Product product, int qty) {
        if (updated == 0) {
            throw new InsufficientStockException(product.getCode(), qty, product.getQuantity());
        }
        publishIfLow(product);
        return new StockChange(product.getCode(), product.getQuantity() + qty, product.getQuantity());
    }

    private static String formatLine(CategoryStockReport row) {
        return "%s | %d | %d | %s".formatted(row.categoryName(), row.productCount(),
                row.totalQuantity(), row.stockValue().toPlainString());
    }

    @Transactional
    public void exportBatch(Map<String, Integer> items) {
        items.forEach((code, qty) -> this.exportStock(code, qty));
    }
}
