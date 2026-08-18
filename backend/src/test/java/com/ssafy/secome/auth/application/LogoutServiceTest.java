package com.ssafy.secome.auth.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.auth.domain.RefreshToken;
import com.ssafy.secome.auth.domain.RefreshTokenRepository;
import com.ssafy.secome.auth.infrastructure.JwtProvider;
import com.ssafy.secome.global.WebSocketSessionRegistry;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class LogoutServiceTest {

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private RefreshTokenRepository repository;

    @Mock
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private LogoutService logoutService;

    // @Transactional 없이 도는 단위 테스트라 동기화를 직접 열어준다. 이걸 안 열면
    // registerSynchronization 자체가 예외다.
    @BeforeEach
    void 트랜잭션_동기화_시작() {
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void 트랜잭션_동기화_정리() {
        TransactionSynchronizationManager.clearSynchronization();
    }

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
    @DisplayName("커밋 후 그 회원의 WebSocket 세션을 끊는다 — 안 끊으면 로그아웃해도 온라인으로 남는다")
    void 커밋_후_세션_종료() {
        RefreshToken stored = RefreshToken.issue(1L, "raw", futureExpiry());
        given(jwtProvider.getMemberIdFromRefreshToken("raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.of(stored));

        logoutService.logout("raw");
        verify(webSocketSessionRegistry, never()).closeAll(ArgumentMatchers.anyLong()); // 커밋 전엔 아직

        commit();
        verify(webSocketSessionRegistry).closeAll(1L);
    }

    @Test
    @DisplayName("롤백되면 세션을 끊지 않는다 — 로그아웃이 실패했는데 연결만 끊긴 상태가 된다")
    void 롤백_시_미종료() {
        RefreshToken stored = RefreshToken.issue(1L, "raw", futureExpiry());
        given(jwtProvider.getMemberIdFromRefreshToken("raw")).willReturn(1L);
        given(repository.findByMemberId(1L)).willReturn(Optional.of(stored));

        logoutService.logout("raw");

        rollback(); // afterCompletion 만 불린다 — 여기에 반응하면 로그아웃이 실패했는데 연결만 끊긴다
        verify(webSocketSessionRegistry, never()).closeAll(ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("만료된 refresh 면 예외 없이 통과하고 삭제하지 않는다")
    void 만료된_refresh_관대처리() {
        given(jwtProvider.getMemberIdFromRefreshToken("expired-raw"))
                .willThrow(new ExpiredJwtException(null, null, "expired"));

        logoutService.logout("expired-raw"); // 예외 없이 통과

        verify(repository, never()).deleteByMemberId(ArgumentMatchers.anyLong());
        commit(); // memberId 를 못 얻었으니 끊을 대상도 없다
        verify(webSocketSessionRegistry, never()).closeAll(ArgumentMatchers.anyLong());
    }

    @Test
    @DisplayName("위조되었거나 typ 이 다르면 AUTH_003, 삭제하지 않는다")
    void 위조된_refresh() {
        given(jwtProvider.getMemberIdFromRefreshToken("forged-raw"))
                .willThrow(new JwtException("타입 불일치"));

        assertThatThrownBy(() -> logoutService.logout("forged-raw"))
                .isInstanceOf(RefreshTokenInvalidException.class);
        verify(repository, never()).deleteByMemberId(ArgumentMatchers.anyLong());
        commit(); // AUTH_003 은 동기화를 등록하기 전에 던진다
        verify(webSocketSessionRegistry, never()).closeAll(ArgumentMatchers.anyLong());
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

    private void commit() {
        TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
    }

    private void rollback() {
        TransactionSynchronizationManager.getSynchronizations()
                .forEach(synchronization -> synchronization.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
    }

    private Instant futureExpiry() {
        return Instant.now().plus(14, ChronoUnit.DAYS);
    }
}
