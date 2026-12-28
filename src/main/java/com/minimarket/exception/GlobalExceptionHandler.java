package com.minimarket.exception;

import jakarta.servlet.http.HttpServletRequest;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(annotations = RestController.class)
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ErrorMessageResolver messageResolver;

    public GlobalExceptionHandler(ErrorMessageResolver messageResolver) {
        this.messageResolver = messageResolver;
    }

    @ExceptionHandler
    public ProblemDetail handleBusiness(BusinessException ex) {
        return problem(HttpStatus.BAD_REQUEST, ex);
    }

    @ExceptionHandler
    public ProblemDetail handleNotFound(NotFoundException ex) {
        return problem(HttpStatus.NOT_FOUND, ex);
    }

    @ExceptionHandler
    public ProblemDetail handleProductNotFound(ProductNotFoundException ex) {
        ProblemDetail problem = problem(HttpStatus.NOT_FOUND, ex);
        problem.setTitle("Product Not Found");
        return problem;
    }

    @ExceptionHandler
    public ProblemDetail handleConflict(ConflictException ex) {
        return problem(HttpStatus.CONFLICT, ex);
    }

    @ExceptionHandler
    public ProblemDetail handleInsufficientStock(InsufficientStockException ex) {
        ProblemDetail problem = problem(HttpStatus.CONFLICT, ex);
        problem.setProperty("productCode", ex.getProductCode());
        problem.setProperty("requested", ex.getRequested());
        problem.setProperty("available", ex.getAvailable());
        return problem;
    }

    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    public ProblemDetail handleWriteFailure(DataAccessException ex, HttpServletRequest request) {
        String conflictKey = conflictKey(ex);
        if (conflictKey == null) {
            return handleUnexpected(ex, request);
        }
        log.warn("{} {} {}", request.getMethod(), request.getRequestURI(),
                ex.getMostSpecificCause().getClass().getName());
        return problem(HttpStatus.CONFLICT, new BusinessException(conflictKey));
    }

    @ExceptionHandler
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("{} {}", request.getMethod(), request.getRequestURI(), ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, new BusinessException("server.error"));
    }

    private static String conflictKey(DataAccessException ex) {
        if (ex.getCause() instanceof ConstraintViolationException cause) {
            return switch (cause.getKind()) {
                case UNIQUE -> "data.conflict";
                case FOREIGN_KEY -> "data.referenced";
                default -> null;
            };
        }
        return ex instanceof OptimisticLockingFailureException ? "data.conflict" : null;
    }

    private ProblemDetail problem(HttpStatus status, BusinessException ex) {
        return ProblemDetail.forStatusAndDetail(status, messageResolver.resolve(ex));
    }
}
