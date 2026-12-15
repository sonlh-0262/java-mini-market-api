package com.minimarket.aspect;

import com.minimarket.entity.Product;
import java.util.Arrays;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.After;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.AfterThrowing;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class StockLoggingAspect {

    private static final Logger log = LoggerFactory.getLogger(StockLoggingAspect.class);

    @Before("com.minimarket.aspect.CommonPointcuts.stockChange()")
    public void logCall(JoinPoint jp) {
        log.info("Gọi {} với {}", jp.getSignature().toShortString(), Arrays.toString(jp.getArgs()));
    }

    @AfterReturning(pointcut = "com.minimarket.aspect.CommonPointcuts.stockChange()", returning = "product")
    public void logSuccess(Product product) {
        log.info("Thành công: {} còn {}", product.getCode(), product.getQuantity());
    }

    @AfterThrowing(pointcut = "com.minimarket.aspect.CommonPointcuts.stockChange()", throwing = "ex")
    public void logFailure(JoinPoint jp, IllegalStateException ex) {
        log.warn("Thất bại {}: {}", jp.getSignature().getName(), ex.getMessage());
    }

    @After("com.minimarket.aspect.CommonPointcuts.stockChange()")
    public void logEnd(JoinPoint jp) {
        log.info("Kết thúc {}", jp.getSignature().getName());
    }
}
