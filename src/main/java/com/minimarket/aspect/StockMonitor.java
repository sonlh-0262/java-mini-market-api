package com.minimarket.aspect;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class StockMonitor {

    private static final Logger log = LoggerFactory.getLogger(StockMonitor.class);

    public void monitor(Object service) {
        log.info("[MONITOR] gọi {}", service.getClass().getSimpleName());
    }

    public void afterChange(Object retVal) {
        log.info("[MONITOR] kết quả {}", retVal);
    }

    public void releaseLock() {
        log.info("[MONITOR] kết thúc thao tác kho");
    }
}
