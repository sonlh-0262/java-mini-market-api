package com.minimarket.aspect;

import com.minimarket.entity.Product;
import com.minimarket.repository.ProductRepository;
import java.time.Clock;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Aspect
@Component
@Order(1)
public class AuditAspect {

    private static final Logger log = LoggerFactory.getLogger(AuditAspect.class);

    private final ProductRepository productRepository;
    private final AuditLog auditLog;
    private final Clock clock;

    public AuditAspect(ProductRepository productRepository, AuditLog auditLog, Clock clock) {
        this.productRepository = productRepository;
        this.auditLog = auditLog;
        this.clock = clock;
    }

    @Around("@annotation(audited) && args(code, qty)")
    public Object audit(ProceedingJoinPoint pjp, Audited audited, String code, int qty) throws Throwable {
        int before = currentQuantity(code);
        try {
            Object result = pjp.proceed();
            record(audited.action(), code, qty, before, currentQuantity(code), "SUCCESS");
            return result;
        } catch (RuntimeException ex) {
            record(audited.action(), code, qty, before, before, "FAILED: " + ex.getMessage());
            throw ex;
        }
    }

    private int currentQuantity(String code) {
        return productRepository.findByCode(code).map(Product::getQuantity).orElse(-1);
    }

    private void record(String action, String code, int qty, int before, int after, String outcome) {
        auditLog.add(new AuditEntry(clock.instant(), action, code, qty, before, after, outcome));
        log.info("AUDIT {} {} qty={} {} -> {} {}", action, code, qty, before, after, outcome);
    }
}
