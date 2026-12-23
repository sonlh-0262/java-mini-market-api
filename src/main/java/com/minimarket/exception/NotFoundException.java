package com.minimarket.exception;

public class NotFoundException extends BusinessException {

    public NotFoundException(String key, Object... args) {
        super(key, args);
    }
}
