package com.minimarket.service;

import com.minimarket.entity.Product;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class StockAlertBroadcaster {

    private final List<StockAlertNotifier> notifiers;

    public StockAlertBroadcaster(List<StockAlertNotifier> notifiers) {
        this.notifiers = notifiers;
    }

    public void broadcast(Product product) {
        notifiers.forEach(notifier -> notifier.notifyLowStock(product));
    }
}
