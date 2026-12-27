package com.minimarket.service;

import com.minimarket.autoconfigure.LowStockNotifier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class LowStockAlertListener {

    private final ObjectProvider<LowStockNotifier> lowStockNotifier;

    public LowStockAlertListener(ObjectProvider<LowStockNotifier> lowStockNotifier) {
        this.lowStockNotifier = lowStockNotifier;
    }

    @TransactionalEventListener
    public void onQuantityChanged(QuantityChangedEvent event) {
        lowStockNotifier.ifAvailable(n -> n.check(event.productCode(), event.quantity()));
    }
}
