package com.minimarket.service;

import com.minimarket.entity.Product;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class LowStockScanner {

    private static final Logger log = LoggerFactory.getLogger(LowStockScanner.class);

    private final InventoryService inventoryService;
    private final StockAlertNotifier notifier;

    public LowStockScanner(InventoryService inventoryService, StockAlertNotifier notifier) {
        this.inventoryService = inventoryService;
        this.notifier = notifier;
    }

    @Scheduled(cron = "${minimarket.stock.scan-cron:0 0 7 * * *}", zone = "Asia/Ho_Chi_Minh")
    @SchedulerLock(name = "lowStockScan", lockAtLeastFor = "5m", lockAtMostFor = "30m")
    public void scan() {
        List<Product> products = inventoryService.findLowStockProducts();
        log.info("Quét tồn kho: {} sản phẩm sắp hết", products.size());
        products.forEach(notifier::notifyLowStock);
    }
}
