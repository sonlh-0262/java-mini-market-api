package com.minimarket.exception;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

@Component
public class ErrorMessageResolver {

    private final MessageSource messageSource;

    public ErrorMessageResolver(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    public String resolve(Throwable ex) {
        if (ex instanceof BusinessException be) {
            return messageSource.getMessage(be.getKey(), be.getArgs(), LocaleContextHolder.getLocale());
        }
        return ex.getMessage();
    }
}
