package com.citytrip.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置对象，绑定签名密钥和过期小时数，供 JwtUtil 使用。
 */
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties {
    private String secret = "replace-with-at-least-32-random-characters";
    private long expirationHours = 24;

    /**
     * 根据 当前对象状态 读取业务数据，返回给调用方继续组装页面结果。
     */
    public String getSecret() {
        return secret;
    }

    /**
     * 接收配置文件中的 JWT 签名密钥并保存到属性对象。
     */
    public void setSecret(String secret) {
        this.secret = secret;
    }

    /**
     * 根据 当前对象状态 读取业务数据，返回给调用方继续组装页面结果。
     */
    public long getExpirationHours() {
        return expirationHours;
    }

    /**
     * 接收配置文件中的 JWT 过期小时数并保存到属性对象。
     */
    public void setExpirationHours(long expirationHours) {
        this.expirationHours = expirationHours;
    }
}
