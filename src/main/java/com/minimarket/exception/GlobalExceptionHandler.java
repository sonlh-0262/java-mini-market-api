package com.minimarket.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import org.hibernate.exception.ConstraintViolationException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationServiceException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    private final ErrorMessageResolver messageResolver;

    public GlobalExceptionHandler(ErrorMessageResolver messageResolver) {
        this.messageResolver = messageResolver;
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getFieldErrors().stream()
                .sorted(Comparator.comparing(FieldError::getField).thenComparing(FieldError::getCode))
                .forEach(error -> errors.putIfAbsent(error.getField(), message(error)));
        return handleExceptionInternal(ex, validationProblem(ex, errors), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(HandlerMethodValidationException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error ->
                errors.putIfAbsent(result.getMethodParameter().getParameterName(), message(error))));
        return handleExceptionInternal(ex, validationProblem(ex, errors), headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        if (status.is5xxServerError()) {
            log.error("{}", request.getDescription(false), ex);
        }
        return super.handleExceptionInternal(ex, body, headers, status, request);
    }

    @ExceptionHandler
    public ProblemDetail handleInvalidParameterType(MethodArgumentTypeMismatchException ex) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, new BusinessException("typeMismatch", ex.getName()));
        return withErrors(problem, Map.of(ex.getName(), problem.getDetail()));
    }

    @ExceptionHandler
    public ProblemDetail handleInvalidField(InvalidFieldException ex) {
        ProblemDetail problem = problem(HttpStatus.BAD_REQUEST, ex);
        return withErrors(problem, Map.of(ex.getField(), problem.getDetail()));
    }

    @ExceptionHandler
    public ProblemDetail handleInvalidInvoice(InvalidInvoiceException ex) {
        String detail = messageResolver.resolve(ex, LocaleContextHolder.getLocale());
        return withErrors(ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, detail),
                Map.of("supplierInvoiceNo", detail));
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
        problem.setType(ProblemTypes.PRODUCT_NOT_FOUND);
        problem.setTitle(message(new BusinessException("product.id.not-found.title")));
        return problem;
    }

    @ExceptionHandler
    public ProblemDetail handleAuthentication(AuthenticationException ex, HttpServletRequest request) {
        if (ex instanceof AuthenticationServiceException) {
            return handleUnexpected(ex, request);
        }
        return problem(HttpStatus.UNAUTHORIZED, new BusinessException("login.failed"));
    }

    @ExceptionHandler
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return problem(HttpStatus.FORBIDDEN, new BusinessException("access.denied"));
    }

    @ExceptionHandler
    public ProblemDetail handleConflict(ConflictException ex) {
        return problem(HttpStatus.CONFLICT, ex);
    }

    @ExceptionHandler
    public ProblemDetail handleInsufficientStock(InsufficientStockException ex) {
        ProblemDetail problem = problem(HttpStatus.CONFLICT, ex);
        problem.setType(ProblemTypes.INSUFFICIENT_STOCK);
        problem.setTitle(message(new BusinessException("inventory.stock.insufficient.title")));
        problem.setProperty("productCode", ex.getProductCode());
        problem.setProperty("requested", ex.getRequested());
        problem.setProperty("available", ex.getAvailable());
        return problem;
    }

    @ExceptionHandler
    public ProblemDetail handleConcurrentUpdate(ConcurrencyFailureException ex, HttpServletRequest request) {
        logWriteFailure(ex, request);
        ProblemDetail problem = problem(HttpStatus.CONFLICT, new BusinessException("data.concurrent-update"));
        problem.setTitle(message(new BusinessException("data.concurrent-update.title")));
        return problem;
    }

    @ExceptionHandler
    public ProblemDetail handleWriteFailure(DataIntegrityViolationException ex, HttpServletRequest request) {
        String conflictKey = conflictKey(ex);
        if (conflictKey == null) {
            return handleUnexpected(ex, request);
        }
        logWriteFailure(ex, request);
        return problem(HttpStatus.CONFLICT, new BusinessException(conflictKey));
    }

    @ExceptionHandler
    public ProblemDetail handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("{} {}", request.getMethod(), request.getRequestURI(), ex);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, new BusinessException("server.error"));
    }

    private static void logWriteFailure(DataAccessException ex, HttpServletRequest request) {
        log.warn("{} {} {}", request.getMethod(), request.getRequestURI(),
                ex.getMostSpecificCause().getClass().getName());
    }

    private static String conflictKey(DataIntegrityViolationException ex) {
        if (ex.getCause() instanceof ConstraintViolationException cause) {
            return switch (cause.getKind()) {
                case UNIQUE -> "data.conflict";
                case FOREIGN_KEY -> "data.referenced";
                default -> null;
            };
        }
        return null;
    }

    private static ProblemDetail validationProblem(ErrorResponse ex, Map<String, String> errors) {
        ProblemDetail problem = ex.getBody();
        problem.setDetail(String.join("; ", errors.values()));
        return withErrors(problem, errors);
    }

    private static ProblemDetail withErrors(ProblemDetail problem, Map<String, String> errors) {
        problem.setType(ProblemTypes.VALIDATION);
        problem.setProperty("errors", errors);
        return problem;
    }

    private String message(BusinessException ex) {
        return messageResolver.resolve(ex, LocaleContextHolder.getLocale());
    }

    private String message(MessageSourceResolvable error) {
        return getMessageSource().getMessage(error, LocaleContextHolder.getLocale());
    }

    private ProblemDetail problem(HttpStatus status, BusinessException ex) {
        return ProblemDetail.forStatusAndDetail(status, message(ex));
    }
}
