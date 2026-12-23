package com.minimarket.exception;

public class ConflictException extends BusinessException {

    public ConflictException(String key, Object... args) {
        super(key, args);
    }
}
