package com.citytrip.common;

import java.time.LocalDateTime;

/**
 * 统一异常响应体，返回状态码、错误消息、请求路径、发生时间和 traceId 给前端。
 */
public class ApiErrorResponse {
    private final int status;
    private final String message;
    private final String path;
    private final LocalDateTime timestamp;
    private final String traceId;

    /**
     * 接收状态码、错误消息、请求路径、时间和 traceId，创建统一错误响应对象。
     */
    public ApiErrorResponse(int status, String message, String path) {
        this(status, message, path, null);
    }

    /**
     * 接收状态码、错误消息、请求路径、时间和 traceId，创建统一错误响应对象。
     */
    public ApiErrorResponse(int status, String message, String path, String traceId) {
        this.status = status;
        this.message = message;
        this.path = path;
        this.timestamp = LocalDateTime.now();
        this.traceId = traceId;
    }

    /**
     * 根据 当前对象状态 读取业务数据，返回给调用方继续组装页面结果。
     */
    public int getStatus() {
        return status;
    }

    /**
     * 根据 当前对象状态 读取业务数据，返回给调用方继续组装页面结果。
     */
    public String getMessage() {
        return message;
    }

    /**
     * 根据 当前对象状态 读取业务数据，返回给调用方继续组装页面结果。
     */
    public String getPath() {
        return path;
    }

    /**
     * 根据 当前对象状态 读取业务数据，返回给调用方继续组装页面结果。
     */
    public LocalDateTime getTimestamp() {
        return timestamp;
    }

    /**
     * 根据 当前对象状态 读取业务数据，返回给调用方继续组装页面结果。
     */
    public String getTraceId() {
        return traceId;
    }
}
