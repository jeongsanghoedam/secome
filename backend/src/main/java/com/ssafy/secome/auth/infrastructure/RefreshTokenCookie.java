package com.ssafy.secome.auth.infrastructure;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

/** 로그인·리이슈 2곳이 공유하는 refresh 쿠키 생성 지점. */
@Component
public class RefreshTokenCookie {

    private static final String COOKIE_NAME = "refreshToken";

    private final boolean secure;
    private final long maxAgeSeconds;

    public RefreshTokenCookie(
            @Value("${refresh-token.cookie.secure}") boolean secure,
            @Value("${jwt.refresh-token-expiry}") long refreshTokenExpiryMillis
    ) {
        this.secure = secure;
        this.maxAgeSeconds = refreshTokenExpiryMillis / 1000;
    }

    public ResponseCookie of(String value) {
        return ResponseCookie.from(COOKIE_NAME, value)
                .httpOnly(true)
                .secure(secure)
                .path("/") // 고정 — dev 는 Caddy 가 prefix 를 떼므로 좁히면 쿠키가 안 붙는다.
                .maxAge(Duration.ofSeconds(maxAgeSeconds))
                .sameSite("Lax") // 인프라가 단일 도메인(same-origin)이라 Lax 로 충분하다.
                .build();
    }
}
