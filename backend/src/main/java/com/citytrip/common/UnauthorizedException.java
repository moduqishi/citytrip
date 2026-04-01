package com.citytrip.common;

/**
 * 未登录或登录态无效异常，拦截器和业务层抛出后统一转换成 401 响应。
 */
public class UnauthorizedException extends RuntimeException {
    /**
     * 接收错误消息并传给父类，统一异常处理器会把该消息返回给前端。
     */
    public UnauthorizedException(String message) {
        super(message);
    }
}
