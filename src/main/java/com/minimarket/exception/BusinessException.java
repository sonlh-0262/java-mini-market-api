package com.minimarket.exception;

public class BusinessException extends RuntimeException {

    private final String key;
    private final Object[] args;

    public BusinessException(String key, Object... args) {
        super(key);
        this.key = key;
        this.args = args.clone();
    }

    public String getKey() {
        return key;
    }

    public Object[] getArgs() {
        return args.clone();
    }
}
