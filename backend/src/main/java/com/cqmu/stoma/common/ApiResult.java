package com.cqmu.stoma.common;

import java.util.UUID;

/**
 * 统一响应体协议：{"code":0,"message":"ok","data":{},"requestId":"R..."}
 */
public class ApiResult<T> {
    private int code;
    private String message;
    private T data;
    private String requestId;

    public ApiResult() {}

    public ApiResult(int code, String message, T data, String requestId) {
        this.code = code;
        this.message = message;
        this.data = data;
        this.requestId = requestId;
    }

    public static <T> ApiResult<T> ok(T data) {
        return new ApiResult<>(0, "ok", data, nextReqId());
    }

    public static ApiResult<Void> ok() {
        return new ApiResult<>(0, "ok", null, nextReqId());
    }

    public static <T> ApiResult<T> error(int code, String message, T data) {
        return new ApiResult<>(code, message, data, nextReqId());
    }

    public static ApiResult<Void> error(int code, String message) {
        return new ApiResult<>(code, message, null, nextReqId());
    }

    private static String nextReqId() {
        return "R" + UUID.randomUUID().toString().replace("-", "").substring(0, 10).toUpperCase();
    }

    public int getCode() { return code; }
    public void setCode(int code) { this.code = code; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public T getData() { return data; }
    public void setData(T data) { this.data = data; }
    public String getRequestId() { return requestId; }
    public void setRequestId(String requestId) { this.requestId = requestId; }
}
