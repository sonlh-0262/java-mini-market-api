package com.minimarket.aspect;

import com.minimarket.dto.StockChange;
import com.minimarket.exception.ErrorMessageResolver;
import java.util.Arrays;
import java.util.Locale;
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

    private final ErrorMessageResolver messageResolver;

    public StockLoggingAspect(ErrorMessageResolver messageResolver) {
        this.messageResolver = messageResolver;
    }

    @Before("com.minimarket.aspect.CommonPointcuts.stockChange()")
    public void logCall(JoinPoint jp) {
        log.info("Gọi {} với {}", jp.getSignature().toShortString(), Arrays.toString(jp.getArgs()));
    }

    @AfterReturning(pointcut = "com.minimarket.aspect.CommonPointcuts.stockChange()", returning = "change")
    public void logSuccess(StockChange change) {
        log.info("Thành công: {} còn {}", change.code(), change.after());
    }

    @AfterThrowing(pointcut = "com.minimarket.aspect.CommonPointcuts.stockChange()", throwing = "ex")
    public void logFailure(JoinPoint jp, RuntimeException ex) {
        log.warn("Thất bại {}: {}", jp.getSignature().getName(), messageResolver.resolve(ex, Locale.ROOT));
    }

    @After("com.minimarket.aspect.CommonPointcuts.stockChange()")
    public void logEnd(JoinPoint jp) {
        log.info("Kết thúc {}", jp.getSignature().getName());
    }
}
