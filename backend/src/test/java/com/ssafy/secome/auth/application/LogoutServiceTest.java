package com.ssafy.secome.auth.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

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
class LogoutServiceTest {

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private RefreshTokenRepository repository;

    @InjectMocks
    private LogoutService logoutService;

    @Test
    @DisplayName("정상 refresh 면 저장행을 삭제한다")
    void 정상_로그아웃() {
        RefreshToken stored = RefreshToken.issue(1L, "raw", futureExpiry());
        given(jwtProvider.getMemberIdFromRefreshToken("raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.of(stored));

        logoutService.logout("raw");

        verify(repository).deleteByMemberId(1L);
    }

    @Test
    @DisplayName("만료된 refresh 면 예외 없이 통과하고 삭제하지 않는다")
    void 만료된_refresh_관대처리() {
        given(jwtProvider.getMemberIdFromRefreshToken("expired-raw"))
                .willThrow(new ExpiredJwtException(null, null, "expired"));

        logoutService.logout("expired-raw"); // 예외 없이 통과

        verify(repository, never()).deleteByMemberId(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("위조되었거나 typ 이 다르면 AUTH_003, 삭제하지 않는다")
    void 위조된_refresh() {
        given(jwtProvider.getMemberIdFromRefreshToken("forged-raw"))
                .willThrow(new JwtException("타입 불일치"));

        assertThatThrownBy(() -> logoutService.logout("forged-raw"))
                .isInstanceOf(RefreshTokenInvalidException.class);
        verify(repository, never()).deleteByMemberId(org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("저장행이 없으면 AUTH_003")
    void 저장행_없음() {
        given(jwtProvider.getMemberIdFromRefreshToken("raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> logoutService.logout("raw"))
                .isInstanceOf(RefreshTokenInvalidException.class);
    }

    @Test
    @DisplayName("저장값과 불일치하는 스테일 토큰이면 AUTH_003, 삭제하지 않는다")
    void 저장값_불일치() {
        RefreshToken stored = RefreshToken.issue(1L, "raw", futureExpiry());
        stored.rotate("new-raw", futureExpiry()); // 저장값은 이제 new-raw
        given(jwtProvider.getMemberIdFromRefreshToken("raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.of(stored));

        assertThatThrownBy(() -> logoutService.logout("raw"))
                .isInstanceOf(RefreshTokenInvalidException.class);
        verify(repository, never()).deleteByMemberId(org.mockito.ArgumentMatchers.anyLong());
    }

    private Instant futureExpiry() {
        return Instant.now().plus(14, ChronoUnit.DAYS);
    }
}
