package com.shiguang.takeout.common;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

@Component
public class JwtUtil {

    private final SecretKey adminKey;
    private final SecretKey userKey;
    private final long expire;

    /**
     * 从 application.yml 读取密钥和有效期。
     * HS256 要求密钥至少 32 字节，配置文件中已使用更长的字符串。
     */
    public JwtUtil(
            @Value("${takeout.jwt.admin-secret}") String adminSecret,
            @Value("${takeout.jwt.user-secret}") String userSecret,
            @Value("${takeout.jwt.expire:604800000}") long expire) {
        this.adminKey = Keys.hmacShaKeyFor(adminSecret.getBytes(StandardCharsets.UTF_8));
        this.userKey = Keys.hmacShaKeyFor(userSecret.getBytes(StandardCharsets.UTF_8));
        this.expire = expire;
    }

    public String createAdminToken(Long id, String username, String name) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("id", id);
        claims.put("username", username);
        claims.put("name", name);
        claims.put("type", "admin");
        return build(claims, adminKey);
    }

    public String createUserToken(Long id) {
        Map<String, Object> claims = new HashMap<>();
        claims.put("id", id);
        claims.put("type", "user");
        return build(claims, userKey);
    }

    private String build(Map<String, Object> claims, SecretKey key) {
        long now = System.currentTimeMillis();
        return Jwts.builder()
                .setClaims(claims)
                .setIssuedAt(new Date(now))
                .setExpiration(new Date(now + expire))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public Claims parseAdminToken(String token) {
        return parse(token, adminKey);
    }

    public Claims parseUserToken(String token) {
        return parse(token, userKey);
    }

    private Claims parse(String token, SecretKey key) {
        if (token == null || token.isBlank()) {
            return null;
        }
        try {
            return Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
        } catch (Exception e) {
            return null;
        }
    }
}