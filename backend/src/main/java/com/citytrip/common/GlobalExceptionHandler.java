package com.citytrip.common;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.UUID;

/**
 * 全局异常处理器，把业务异常、参数校验异常和未知异常统一转换成 ApiErrorResponse。
 */
@RestControllerAdvice
public class GlobalExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final String GENERIC_ERROR_MESSAGE = "服务器内部异常，请稍后重试";

    /**
     * 接收 BadRequestException 和当前请求，转换成 400 ApiErrorResponse 返回给前端。
     */
    @ExceptionHandler(BadRequestException.class)
    public ResponseEntity<ApiErrorResponse> handleBadRequest(BadRequestException e, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    /**
     * 接收 UnauthorizedException 和当前请求，转换成 401 ApiErrorResponse 返回给前端。
     */
    @ExceptionHandler(UnauthorizedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnauthorized(UnauthorizedException e, HttpServletRequest request) {
        return build(HttpStatus.UNAUTHORIZED, e.getMessage(), request);
    }

    /**
     * 接收 NotFoundException 和当前请求，转换成 404 ApiErrorResponse 返回给前端。
     */
    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNotFound(NotFoundException e, HttpServletRequest request) {
        return build(HttpStatus.NOT_FOUND, e.getMessage(), request);
    }

    /**
     * 接收服务层参数异常，按 400 参数错误返回统一错误响应。
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException e, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, e.getMessage(), request);
    }

    /**
     * 接收 @Valid 请求体校验异常，提取第一条字段错误返回给表单页面。
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodArgumentNotValid(MethodArgumentNotValidException e,
                                                                         HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, firstValidationMessage(e), request);
    }

    /**
     * 接收查询参数绑定异常，提取第一条可读错误返回给前端。
     */
    @ExceptionHandler(BindException.class)
    public ResponseEntity<ApiErrorResponse> handleBindException(BindException e, HttpServletRequest request) {
        return build(HttpStatus.BAD_REQUEST, firstValidationMessage(e), request);
    }

    /**
     * 兜底处理未知异常，记录日志后返回 500，避免堆栈暴露给前端。
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleException(Exception e, HttpServletRequest request) {
        String traceId = UUID.randomUUID().toString();
        log.error("Unhandled exception, traceId={}", traceId, e);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, GENERIC_ERROR_MESSAGE, request, traceId);
    }

    /**
     * 根据 status、message、request 组装下游需要的对象、查询条件或展示文案。
     */
    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String message, HttpServletRequest request) {
        return build(status, message, request, null);
    }

    /**
     * 根据 status、message、request、traceId 组装下游需要的对象、查询条件或展示文案。
     */
    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String message, HttpServletRequest request, String traceId) {
        String path = request == null ? null : request.getRequestURI();
        ApiErrorResponse body = new ApiErrorResponse(status.value(), message, path, traceId);
        return ResponseEntity.status(status).body(body);
    }

    /**
     * 从字段校验结果中取第一条错误消息，没有字段错误时返回默认文案。
     */
    private String firstValidationMessage(BindException e) {
        FieldError fieldError = e.getBindingResult().getFieldError();
        if (fieldError == null) {
            return "Request validation failed";
        }
        String message = fieldError.getDefaultMessage();
        if (message == null || message.trim().isEmpty()) {
            return fieldError.getField() + " is invalid";
        }
        return message;
    }
}
