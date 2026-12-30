package com.minimarket.exception;

import java.util.Locale;
import org.springframework.context.MessageSource;
import org.springframework.stereotype.Component;

@Component
public class ErrorMessageResolver {

    private final MessageSource messageSource;

    public ErrorMessageResolver(MessageSource messageSource) {
        this.messageSource = messageSource;
    }

    public String resolve(Throwable ex, Locale locale) {
        if (ex instanceof BusinessException be) {
            return messageSource.getMessage(be.getKey(), be.getArgs(), locale);
        }
        if (ex instanceof InvalidInvoiceException invalid) {
            return messageSource.getMessage(invalid.getMessage(), new Object[] {invalid.getInvoiceNo()}, locale);
        }
        return ex.getMessage();
    }
}
