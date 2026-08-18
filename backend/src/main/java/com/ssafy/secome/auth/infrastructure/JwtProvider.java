package com.ssafy.secome.auth.infrastructure;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;

import java.time.Instant;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

public class JwtProvider {

    // access 와 refresh 를 같은 키로 서명하므로 용도를 클레임에 박고, 검증할 때 반드시 대조한다.
    private static final String TYPE_CLAIM = "typ";
    private static final String TYPE_ACCESS = "access";
    private static final String TYPE_REFRESH = "refresh";

    private final SecretKey secretKey;
    private final long accessTokenExpiry;
    private final long refreshTokenExpiry;

    public JwtProvider(String secret, long accessTokenExpiry, long refreshTokenExpiry) {
        this.secretKey = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.accessTokenExpiry = accessTokenExpiry;
        this.refreshTokenExpiry = refreshTokenExpiry;
    }

    public String createAccessToken(Long memberId) {
        return builder(memberId, TYPE_ACCESS, accessTokenExpiry).compact();
    }

    public String createRefreshToken(Long memberId) {
        return builder(memberId, TYPE_REFRESH, refreshTokenExpiry).compact();
    }

    public Long getMemberIdFromAccessToken(String token) {
        return Long.parseLong(parse(token, TYPE_ACCESS).getSubject());
    }

    public Long getMemberIdFromRefreshToken(String token) {
        return Long.parseLong(parse(token, TYPE_REFRESH).getSubject());
    }

    public Instant getRefreshTokenExpiry() {
        return Instant.now().plusMillis(refreshTokenExpiry);
    }

    public long getAccessTokenExpirySeconds() {
        return accessTokenExpiry / 1000;
    }

    private JwtBuilder builder(Long memberId, String type, long expiry) {
        Date now = new Date();
        return Jwts.builder()
                .subject(String.valueOf(memberId))
                .claim(TYPE_CLAIM, type)
                .issuedAt(now)
                .expiration(new Date(now.getTime() + expiry))
                .signWith(secretKey);
    }

    private Claims parse(String token, String expectedType) {
        Claims claims = Jwts.parser()
                .verifyWith(secretKey)
                .build()
                .parseSignedClaims(token)
                .getPayload();

        if (!expectedType.equals(claims.get(TYPE_CLAIM, String.class))) {
            throw new JwtException("기대한 토큰 유형이 아닙니다: " + expectedType);
        }
        return claims;
    }
}
