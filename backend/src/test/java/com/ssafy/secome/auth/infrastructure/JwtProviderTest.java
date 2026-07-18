package com.ssafy.secome.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.jsonwebtoken.JwtException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class JwtProviderTest {

    private final JwtProvider jwtProvider =
            new JwtProvider("test-secret-key-for-hs256-must-be-32-bytes-or-longer", 60_000L, 120_000L);

    @Test
    @DisplayName("access 토큰에서 memberId 를 꺼낸다")
    void access_토큰_파싱() {
        String token = jwtProvider.createAccessToken(42L);

        assertThat(jwtProvider.getMemberIdFromAccessToken(token)).isEqualTo(42L);
    }

    @Test
    @DisplayName("refresh 토큰은 access 토큰으로 통하지 않는다")
    void refresh_토큰은_access_로_못쓴다() {
        String refreshToken = jwtProvider.createRefreshToken(42L);

        assertThatThrownBy(() -> jwtProvider.getMemberIdFromAccessToken(refreshToken))
                .isInstanceOf(JwtException.class);
    }

    @Test
    @DisplayName("access 토큰은 재발급에 쓰이지 않는다")
    void access_토큰은_refresh_로_못쓴다() {
        String accessToken = jwtProvider.createAccessToken(42L);

        assertThatThrownBy(() -> jwtProvider.getMemberIdFromRefreshToken(accessToken))
                .isInstanceOf(JwtException.class);
    }
}
