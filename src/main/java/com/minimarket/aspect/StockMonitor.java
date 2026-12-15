package com.minimarket.aspect;

public class StockMonitor {

    public void monitor(Object service) {
        System.out.println("[MONITOR] gọi " + service.getClass().getSimpleName());
    }

    public void afterChange(Object retVal) {
        System.out.println("[MONITOR] kết quả " + retVal);
    }

    public void releaseLock() {
        System.out.println("[MONITOR] kết thúc thao tác kho");
    }
}
