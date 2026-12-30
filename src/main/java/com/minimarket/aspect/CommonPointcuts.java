package com.minimarket.aspect;

import org.aspectj.lang.annotation.Pointcut;

public class CommonPointcuts {

    @Pointcut("within(com.minimarket.service..*)")
    public void serviceLayer() {
    }

    @Pointcut("execution(com.minimarket.dto.StockChange com.minimarket.service.InventoryService.*(..))")
    public void stockChange() {
    }
}
