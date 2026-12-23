package com.minimarket.service;

import com.minimarket.autoconfigure.LowStockNotifier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class LowStockAlertListener {

    private final StockAlertNotifier notifier;
    private final ObjectProvider<LowStockNotifier> lowStockNotifier;

    public LowStockAlertListener(@Qualifier("emailStockAlertNotifier") StockAlertNotifier notifier,
                                 ObjectProvider<LowStockNotifier> lowStockNotifier) {
        this.notifier = notifier;
        this.lowStockNotifier = lowStockNotifier;
    }

    @TransactionalEventListener
    public void onLowStock(LowStockEvent event) {
        notifier.lowStock(event.product());
    }

    @TransactionalEventListener
    public void onQuantityChanged(QuantityChangedEvent event) {
        lowStockNotifier.ifAvailable(n -> n.check(event.productCode(), event.quantity()));
    }
}
