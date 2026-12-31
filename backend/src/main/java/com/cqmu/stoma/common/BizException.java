package com.cqmu.stoma.common;

import org.springframework.http.HttpStatus;

/**
 * 【自定义业务异常类】
 * 作用：当业务逻辑不满足条件时（如：密码输错、无权查看他人患者、绑定码过期），
 *      在 Service/Controller 里直接 throw new BizException(业务错误码, HTTP状态码, 中文提示)。
 *      会被 GlobalExceptionHandler 统一捕获并转成标准 JSON 返回给前端。
 */
public class BizException extends RuntimeException {
    /** 业务错误码（例如 40101 账号密码错、40302 越权访问） */
    private final int code;
    /** HTTP 响应状态码（例如 400 / 401 / 403 / 404 / 409） */
    private final HttpStatus httpStatus;
    /** 可选的附加错误详情对象 */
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
