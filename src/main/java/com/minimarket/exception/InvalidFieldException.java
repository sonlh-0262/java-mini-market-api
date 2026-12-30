package com.minimarket.exception;

public class InvalidFieldException extends BusinessException {

    private final String field;

    public InvalidFieldException(String field, String key, Object... args) {
        super(key, args);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
