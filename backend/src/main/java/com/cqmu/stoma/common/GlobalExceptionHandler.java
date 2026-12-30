package com.cqmu.stoma.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * 全局异常映射（严格对齐设计文档第 6 节错误码：400/401/403/409/410(1001)/409(1002)/422/500）
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResult<Object>> handleBiz(BizException ex) {
        return ResponseEntity.status(ex.getHttpStatus())
                .body(ApiResult.error(ex.getCode(), ex.getMessage(), ex.getDetail()));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResult<Map<String, String>>> handleValid(MethodArgumentNotValidException ex) {
        var fe = ex.getBindingResult().getFieldError();
        String field = fe != null ? fe.getField() : "unknown";
        String reason = fe != null ? fe.getDefaultMessage() : "参数格式错误";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResult.error(400, reason, Map.of("field", field, "reason", reason)));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResult<Void>> handleOther(Exception ex) {
        // 隐藏内部堆栈，仅返回统一错误码与 requestId
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResult.error(500, "服务繁忙，请稍后重试"));
    }
}
