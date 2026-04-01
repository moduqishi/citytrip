package com.citytrip.common;

import lombok.Data;

/**
 * 旧版通用响应包装，保留 code、message、data 三段式结构以兼容部分接口。
 */
@Data
public class Result<T> {
    private Integer code;
    private String msg;
    private T data;

    /**
     * 接收业务数据并包装成成功 Result，返回 code=200、message=success 和 data。
     */
    public static <T> Result<T> success(T data) {
        Result<T> result = new Result<>();
        result.setCode(200);
        result.setMsg("success");
        result.setData(data);
        return result;
    }

    /**
     * 接收业务数据并包装成成功 Result，返回 code=200、message=success 和 data。
     */
    public static <T> Result<T> success() {
        return success(null);
    }

    /**
     * 接收错误码和错误消息并包装成失败 Result，兼容旧版前端响应结构。
     */
    public static <T> Result<T> error(String msg) {
        return error(500, msg);
    }

    /**
     * 接收错误码和错误消息并包装成失败 Result，兼容旧版前端响应结构。
     */
    public static <T> Result<T> error(Integer code, String msg) {
        Result<T> result = new Result<>();
        result.setCode(code);
        result.setMsg(msg);
        return result;
    }
}
