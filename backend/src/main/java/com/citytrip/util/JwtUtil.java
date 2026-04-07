package com.citytrip.util;

import com.citytrip.config.JwtProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 工具类，按配置密钥生成登录令牌，并从请求令牌中解析用户 ID。
 */
@Component
public class JwtUtil {
    private static final int MIN_SECRET_LENGTH = 32;
    private static final long ONE_HOUR_MILLIS = 60L * 60L * 1000L;
    private static final long MAX_EXPIRATION_HOURS = 24L * 365L * 10L;

    private final SecretKey secretKey;
    private final long expirationTimeMillis;

    /**
     * 接收 jwtProperties 依赖并保存，后续方法通过它访问数据库、配置或外部接口。
     */
    public JwtUtil(JwtProperties jwtProperties) {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.trim().length() < MIN_SECRET_LENGTH) {
            throw new IllegalStateException("app.jwt.secret must be at least 32 characters long");
        }

        this.secretKey = Keys.hmacShaKeyFor(secret.trim().getBytes(StandardCharsets.UTF_8));
        long expirationHours = Math.max(jwtProperties.getExpirationHours(), 1);
        long boundedHours = Math.min(expirationHours, MAX_EXPIRATION_HOURS);
        this.expirationTimeMillis = boundedHours * ONE_HOUR_MILLIS;
    }

    /**
     * 根据用户 ID 生成包含过期时间和签名的 JWT 字符串。
     */
    public String generateToken(Long userId, Integer role) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("userId", userId);
        claims.put("role", role);

        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(new Date(System.currentTimeMillis()))
                .setExpiration(new Date(System.currentTimeMillis() + expirationTimeMillis))
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    /**
     * 解析 JWT 并校验签名和过期时间，成功时返回用户 ID。
     */
    public Claims parseToken(String token) {
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(secretKey)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (Exception e) {
            return null;
        }
    }
}
