package com.citytrip.common;

/**
 * 业务参数错误异常，GlobalExceptionHandler 会把它转换成 400 响应返回给前端。
 */
public class BadRequestException extends RuntimeException {
    /**
     * 接收错误消息并传给父类，统一异常处理器会把该消息返回给前端。
     */
    public BadRequestException(String message) {
        super(message);
    }
}
