package com.citytrip.common;

/**
 * 资源不存在异常，用于用户、POI、行程、社区帖子等查询不到时返回 404。
 */
public class NotFoundException extends RuntimeException {
    /**
     * 接收错误消息并传给父类，统一异常处理器会把该消息返回给前端。
     */
    public NotFoundException(String message) {
        super(message);
    }
}
