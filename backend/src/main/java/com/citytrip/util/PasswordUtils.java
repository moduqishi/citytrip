package com.citytrip.util;

import org.springframework.security.crypto.bcrypt.BCrypt;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * 密码工具类，优先使用 BCrypt 进行加密校验，同时兼容旧版 SHA-256 密码哈希。
 */
public final class PasswordUtils {
    private static final String BCRYPT_MARKER = "BCRYPT";

    /**
     * 私有构造器阻止工具类或常量类被实例化。
     */
    private PasswordUtils() {
    }

    /**
     * 使用 BCrypt 加密明文密码，并添加当前版本存储标记。
     */
    public static String hashPassword(String password) {
        return BCrypt.hashpw(password, BCrypt.gensalt(12));
    }

    /**
     * 校验明文密码是否匹配数据库中的 BCrypt 或旧版 SHA-256 哈希。
     */
    public static boolean matchesPassword(String rawPassword, String storedHash, String storedSalt) {
        if (!hasText(rawPassword) || !hasText(storedHash)) {
            return false;
        }
        if (isBcryptHash(storedHash)) {
            return BCrypt.checkpw(rawPassword, storedHash);
        }
        return legacyHashPassword(rawPassword, storedSalt).equals(storedHash);
    }

    /**
     * 判断数据库中的旧密码哈希是否需要在下次登录成功后升级为 BCrypt。
     */
    public static boolean needsRehash(String storedHash) {
        return !isBcryptHash(storedHash);
    }

    /**
     * 返回当前 BCrypt 密码存储标记，写入 user.password_salt。
     */
    public static String bcryptStorageMarker() {
        return BCRYPT_MARKER;
    }

    /**
     * 按旧版 SHA-256 方式计算密码哈希，用于兼容历史用户。
     */
    private static String legacyHashPassword(String password, String salt) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] input = (salt + ":" + password).getBytes(StandardCharsets.UTF_8);
            return toHex(digest.digest(input));
        } catch (Exception e) {
            throw new IllegalStateException("密码加密失败", e);
        }
    }

    /**
     * 把 bytes 转换成 Controller 或前端需要的返回对象。
     */
    private static String toHex(byte[] bytes) {
        StringBuilder builder = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            builder.append(String.format("%02x", b));
        }
        return builder.toString();
    }

    /**
     * 根据 value 判断当前业务条件是否成立。
     */
    private static boolean isBcryptHash(String value) {
        return hasText(value) && (value.startsWith("$2a$") || value.startsWith("$2b$") || value.startsWith("$2y$"));
    }

    /**
     * 根据 value 判断目标数据是否具备所需状态或字段。
     */
    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
