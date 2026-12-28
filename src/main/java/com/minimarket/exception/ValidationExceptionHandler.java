package com.minimarket.exception;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.context.MessageSource;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;

@RestControllerAdvice(annotations = RestController.class)
@Order(Ordered.HIGHEST_PRECEDENCE)
public class ValidationExceptionHandler {

    private final MessageSource messageSource;

    public ValidationExceptionHandler(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    @ExceptionHandler
    public ProblemDetail handleInvalidFields(MethodArgumentNotValidException ex, Locale locale) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getFieldErrors().forEach(error ->
                errors.putIfAbsent(error.getField(), messageSource.getMessage(error, locale)));
        return problem(ex, errors, locale);
    }

    @ExceptionHandler
    public ProblemDetail handleInvalidParameters(HandlerMethodValidationException ex, Locale locale) {
        Map<String, String> errors = new LinkedHashMap<>();
        ex.getParameterValidationResults().forEach(result -> result.getResolvableErrors().forEach(error ->
                errors.putIfAbsent(result.getMethodParameter().getParameterName(),
                        messageSource.getMessage(error, locale))));
        return problem(ex, errors, locale);
    }

    private ProblemDetail problem(ErrorResponse ex, Map<String, String> errors, Locale locale) {
        ProblemDetail problem = ex.updateAndGetBody(messageSource, locale);
        problem.setProperty("errors", errors);
        return problem;
    }
}
