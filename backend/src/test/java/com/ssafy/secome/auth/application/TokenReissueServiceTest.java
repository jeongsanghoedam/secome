package com.ssafy.secome.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.auth.domain.RefreshToken;
import com.ssafy.secome.auth.domain.RefreshTokenRepository;
import com.ssafy.secome.auth.infrastructure.JwtProvider;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class TokenReissueServiceTest {

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private RefreshTokenStore store;

    @InjectMocks
    private TokenReissueService tokenReissueService;

    @Test
    @DisplayName("정상 refresh 면 새 access 와 회전된 refresh 를 반환한다")
    void 정상_리이슈() {
        RefreshToken stored = RefreshToken.issue(1L, "old-raw", futureExpiry());
        given(jwtProvider.getMemberIdFromRefreshToken("old-raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.of(stored));
        given(store.issueFor(1L)).willReturn("new-raw");
        given(jwtProvider.createAccessToken(1L)).willReturn("new-access");
        given(jwtProvider.getAccessTokenExpirySeconds()).willReturn(1800L);

        TokenReissueResult result = tokenReissueService.reissue("old-raw");

        assertThat(result.accessToken()).isEqualTo("new-access");
        assertThat(result.rotatedRefreshToken()).isEqualTo("new-raw");
        assertThat(result.accessExpiresInSeconds()).isEqualTo(1800L);
    }

    @Test
    @DisplayName("만료된 refresh 면 AUTH_004")
    void 만료된_refresh() {
        given(jwtProvider.getMemberIdFromRefreshToken("expired-raw"))
                .willThrow(new ExpiredJwtException(null, null, "expired"));

        assertThatThrownBy(() -> tokenReissueService.reissue("expired-raw"))
                .isInstanceOf(RefreshTokenExpiredException.class);
    }

    @Test
    @DisplayName("위조되었거나 typ 이 다르면 AUTH_003")
    void 위조된_refresh() {
        given(jwtProvider.getMemberIdFromRefreshToken("forged-raw"))
                .willThrow(new JwtException("타입 불일치"));

        assertThatThrownBy(() -> tokenReissueService.reissue("forged-raw"))
                .isInstanceOf(RefreshTokenInvalidException.class);
    }

    @Test
    @DisplayName("저장행이 없으면 AUTH_003")
    void 저장행_없음() {
        given(jwtProvider.getMemberIdFromRefreshToken("raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> tokenReissueService.reissue("raw"))
                .isInstanceOf(RefreshTokenInvalidException.class);
    }

    @Test
    @DisplayName("회전 후 옛 refresh 를 다시 제출하면 AUTH_003 (재사용 차단)")
    void 회전된_옛_refresh_재사용() {
        RefreshToken stored = RefreshToken.issue(1L, "old-raw", futureExpiry());
        stored.rotate("new-raw", futureExpiry()); // 이미 한 번 회전됨 — 저장값은 이제 new-raw
        given(jwtProvider.getMemberIdFromRefreshToken("old-raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.of(stored));

        assertThatThrownBy(() -> tokenReissueService.reissue("old-raw"))
                .isInstanceOf(RefreshTokenInvalidException.class);
    }

    private Instant futureExpiry() {
        return Instant.now().plus(14, ChronoUnit.DAYS);
    }
}
