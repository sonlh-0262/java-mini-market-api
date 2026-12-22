package com.minimarket.service;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class LowStockAlertListener {

    private final StockAlertNotifier notifier;

    public LowStockAlertListener(@Qualifier("emailStockAlertNotifier") StockAlertNotifier notifier) {
        this.notifier = notifier;
    }

    @TransactionalEventListener
    public void onLowStock(LowStockEvent event) {
        notifier.lowStock(event.product());
    }
}
