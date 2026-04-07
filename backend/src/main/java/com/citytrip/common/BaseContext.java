package com.citytrip.common;

/**
 * ThreadLocal-based context holder for passing current user identity
 * across the request lifecycle without polluting method signatures.
 *
 * Populated by {@code AuthInterceptor#preHandle} and cleared in
 * {@code AuthInterceptor#afterCompletion}.
 */
public final class BaseContext {

    private static final ThreadLocal<Long> CURRENT_USER_ID = new ThreadLocal<>();
    private static final ThreadLocal<Integer> CURRENT_USER_ROLE = new ThreadLocal<>();

    /**
     * 私有构造器阻止工具类或常量类被实例化。
     */
    private BaseContext() {
    }

    /**
     * 把 AuthInterceptor 解析出的用户 ID 写入当前请求线程上下文。
     */
    public static void setCurrentUserId(Long userId) {
        CURRENT_USER_ID.set(userId);
    }

    /**
     * 读取当前请求线程中的用户 ID，Controller 和 Service 用它识别登录用户。
     */
    public static Long getCurrentUserId() {
        return CURRENT_USER_ID.get();
    }

    /**
     * 把当前登录用户角色写入线程上下文，供管理员拦截器判断权限。
     */
    public static void setCurrentUserRole(Integer role) {
        CURRENT_USER_ROLE.set(role);
    }

    /**
     * 读取当前请求线程中的用户角色，供权限校验使用。
     */
    public static Integer getCurrentUserRole() {
        return CURRENT_USER_ROLE.get();
    }

    /**
     * Must be called at the end of every request to prevent memory leaks
     * in thread-pooled servlet containers.
     */
    public static void remove() {
        CURRENT_USER_ID.remove();
        CURRENT_USER_ROLE.remove();
    }
}
