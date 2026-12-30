package com.cqmu.stoma.common;

import org.springframework.http.HttpStatus;

public class BizException extends RuntimeException {
    private final int code;
    private final HttpStatus httpStatus;
    private final Object detail;

    public BizException(int code, HttpStatus httpStatus, String message) {
        this(code, httpStatus, message, null);
    }

    public BizException(int code, HttpStatus httpStatus, String message, Object detail) {
        super(message);
        this.code = code;
        this.httpStatus = httpStatus;
        this.detail = detail;
    }

    public int getCode() { return code; }
    public HttpStatus getHttpStatus() { return httpStatus; }
    public Object getDetail() { return detail; }
}
