package com.cqmu.stoma.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * 全局异常处理器（项目的“安全气囊”）
 * 作用：不管哪个接口抛出了异常，都会被这里统一接住，转换成前端能看懂的标准 JSON：
 *      { "code": 错误码, "message": "给用户看的中文提示", "data": 详情, "requestId": "追踪号" }
 * 好处：前端不用自己猜报错格式，也不会把后端的 Java 堆栈信息泄露给浏览器。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 处理我们业务代码里主动抛出的异常（比如“账号已锁定”“无权访问该患者”） */
    @ExceptionHandler(BizException.class)
    public ResponseEntity<ApiResult<Object>> handleBiz(BizException ex) {
        return ResponseEntity.status(ex.getHttpStatus())
                .body(ApiResult.error(ex.getCode(), ex.getMessage(), ex.getDetail()));
    }

    /** 处理前端传参校验不通过的异常（比如 @NotBlank 必填项没填） */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResult<Map<String, String>>> handleValid(MethodArgumentNotValidException ex) {
        var fe = ex.getBindingResult().getFieldError();
        String field = fe != null ? fe.getField() : "unknown";
        String reason = fe != null ? fe.getDefaultMessage() : "参数格式错误";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResult.error(400, reason, Map.of("field", field, "reason", reason)));
    }

    /** 兜底处理所有没预料到的系统异常，避免把内部代码细节暴露出去 */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResult<Void>> handleOther(Exception ex) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResult.error(500, "服务繁忙，请稍后重试"));
    }
}
