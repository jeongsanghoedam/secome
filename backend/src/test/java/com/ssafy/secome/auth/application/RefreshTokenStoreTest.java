package com.ssafy.secome.auth.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.auth.domain.RefreshToken;
import com.ssafy.secome.auth.domain.RefreshTokenRepository;
import com.ssafy.secome.auth.infrastructure.JwtProvider;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class RefreshTokenStoreTest {

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private JwtProvider jwtProvider;

    @InjectMocks
    private RefreshTokenStore refreshTokenStore;

    @Test
    @DisplayName("기존 저장행이 있으면 새로 저장하지 않고 회전한다")
    void 기존_행_회전() {
        RefreshToken stored = RefreshToken.issue(1L, "old-raw", futureExpiry());
        given(jwtProvider.createRefreshToken(1L)).willReturn("new-raw");
        given(jwtProvider.getRefreshTokenExpiry()).willReturn(futureExpiry());
        given(repository.findByMemberId(1L)).willReturn(Optional.of(stored));

        String result = refreshTokenStore.issueFor(1L);

        assertThat(result).isEqualTo("new-raw");
        assertThat(stored.matches("new-raw")).isTrue();
        verify(repository, never()).save(ArgumentMatchers.any());
    }

    @Test
    @DisplayName("저장행이 없으면 새로 발급해 저장한다")
    void 신규_발급_저장() {
        given(jwtProvider.createRefreshToken(1L)).willReturn("new-raw");
        given(jwtProvider.getRefreshTokenExpiry()).willReturn(futureExpiry());
        given(repository.findByMemberId(1L)).willReturn(Optional.empty());

        String result = refreshTokenStore.issueFor(1L);

        assertThat(result).isEqualTo("new-raw");
        verify(repository).save(ArgumentMatchers.argThat(saved -> saved.matches("new-raw")));
    }

    private Instant futureExpiry() {
        return Instant.now().plus(14, ChronoUnit.DAYS);
    }
}
