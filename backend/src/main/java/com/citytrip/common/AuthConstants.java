package com.citytrip.common;

/**
 * 认证模块共享常量，集中维护 JWT 请求头、Bearer 前缀和请求属性中的用户身份字段名。
 */
public final class AuthConstants {
    public static final String LOGIN_USER_ID = "LOGIN_USER_ID";
    public static final String LOGIN_USER_ROLE = "LOGIN_USER_ROLE";

    /**
     * 私有构造器阻止工具类或常量类被实例化。
     */
    private AuthConstants() {
    }
}
