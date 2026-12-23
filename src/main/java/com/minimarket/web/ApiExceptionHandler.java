package com.minimarket.web;

import com.minimarket.exception.BusinessException;
import com.minimarket.exception.ConflictException;
import com.minimarket.exception.ErrorMessageResolver;
import com.minimarket.exception.NotFoundException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private final ErrorMessageResolver messageResolver;

    public ApiExceptionHandler(ErrorMessageResolver messageResolver) {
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
    public ProblemDetail handleConflict(ConflictException ex) {
        return problem(HttpStatus.CONFLICT, ex);
    }

    @ExceptionHandler({DataIntegrityViolationException.class, OptimisticLockingFailureException.class})
    public ProblemDetail handleDataConflict() {
        return problem(HttpStatus.CONFLICT, new ConflictException("data.conflict"));
    }

    private ProblemDetail problem(HttpStatus status, BusinessException ex) {
        return ProblemDetail.forStatusAndDetail(status, messageResolver.resolve(ex));
    }
}
