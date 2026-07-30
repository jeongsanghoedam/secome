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

    /** 로그아웃용 만료 쿠키. 이름·Path 가 of() 와 같아야 브라우저가 지운다. */
    public ResponseCookie expired() {
        return ResponseCookie.from(COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secure)
                .path("/") // of() 와 동일해야 삭제됨 — 다르면 조용히 남는다.
                .maxAge(Duration.ZERO) // 즉시 만료
                .sameSite("Lax")
                .build();
    }
}
