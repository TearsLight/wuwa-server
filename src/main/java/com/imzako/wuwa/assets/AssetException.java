package com.imzako.wuwa.assets;

import org.springframework.http.HttpStatus;

public final class AssetException extends RuntimeException {

    private final HttpStatus status;
    private final String code;

    public AssetException(HttpStatus status, String code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }
}
