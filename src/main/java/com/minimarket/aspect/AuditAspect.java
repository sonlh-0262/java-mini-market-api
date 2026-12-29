package com.minimarket.aspect;

import com.minimarket.dto.StockChange;
import com.minimarket.entity.Product;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.repository.ProductRepository;
import java.time.Clock;
import java.util.Locale;
import java.util.Optional;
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
    private final ErrorMessageResolver messageResolver;

    public AuditAspect(ProductRepository productRepository, AuditLog auditLog, Clock clock,
                       ErrorMessageResolver messageResolver) {
        this.productRepository = productRepository;
        this.auditLog = auditLog;
        this.clock = clock;
        this.messageResolver = messageResolver;
    }

    @Around("@annotation(audited) && args(code, qty)")
    public Object audit(ProceedingJoinPoint pjp, Audited audited, String code, int qty) throws Throwable {
        return audit(pjp, audited.action(), code, qty, currentQuantity(code));
    }

    @Around("@annotation(audited) && args(productId, qty)")
    public Object audit(ProceedingJoinPoint pjp, Audited audited, Long productId, int qty) throws Throwable {
        Optional<Product> product = productRepository.findById(productId);
        return audit(pjp, audited.action(), product.map(Product::getCode).orElse("id=" + productId), qty,
                product.map(Product::getQuantity).orElse(-1));
    }

    private Object audit(ProceedingJoinPoint pjp, String action, String code, int qty, int before) throws Throwable {
        try {
            Object result = pjp.proceed();
            if (result instanceof StockChange change) {
                record(action, code, qty, change.before(), change.after(), "SUCCESS");
            } else {
                record(action, code, qty, before, currentQuantity(code), "SUCCESS");
            }
            return result;
        } catch (RuntimeException ex) {
            record(action, code, qty, before, before, "FAILED: " + messageResolver.resolve(ex, Locale.ROOT));
            throw ex;
        }
    }

    private int currentQuantity(String code) {
        return productRepository.findByNormalizedCode(code).map(Product::getQuantity).orElse(-1);
    }

    private void record(String action, String code, int qty, int before, int after, String outcome) {
        auditLog.add(new AuditEntry(clock.instant(), action, code, qty, before, after, outcome));
        log.info("AUDIT {} {} qty={} {} -> {} {}", action, code, qty, before, after, outcome);
    }
}
