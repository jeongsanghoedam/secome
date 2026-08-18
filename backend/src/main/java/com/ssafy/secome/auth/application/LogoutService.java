package com.ssafy.secome.auth.application;

import com.ssafy.secome.auth.domain.RefreshToken;
import com.ssafy.secome.auth.domain.RefreshTokenRepository;
import com.ssafy.secome.auth.infrastructure.JwtProvider;
import com.ssafy.secome.global.WebSocketSessionRegistry;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Service
@RequiredArgsConstructor
public class LogoutService {

    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository repository;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    /** 저장된 refresh 를 지운다. 저장행 없음/위조/불일치는 AUTH_003. 만료 refresh 만 관대 처리(쿠키만 만료). */
    @Transactional
    public void logout(String rawRefreshToken) {
        Long memberId;
        try {
            memberId = jwtProvider.getMemberIdFromRefreshToken(rawRefreshToken);
        } catch (ExpiredJwtException e) {
            // 쿠키만 만료시키고 끝(다음 로그인 UPSERT 로 덮임). memberId 를 못 얻어 세션은 못 끊는다 —
            // 소켓은 살아 있을 수 있고, 그 경로는 프론트 deactivate() 가 처리한다.
            return;
        } catch (JwtException e) {
            throw new RefreshTokenInvalidException(); // AUTH_003: 위조 / typ 불일치
        }

        RefreshToken stored = repository.findByMemberId(memberId)
                .orElseThrow(RefreshTokenInvalidException::new); // AUTH_003: 저장행 없음
        if (!stored.matches(rawRefreshToken)) {
            throw new RefreshTokenInvalidException(); // AUTH_003: 저장값 불일치(스테일 토큰)
        }
        repository.deleteByMemberId(memberId);
        closeSessionsAfterCommit(memberId);
    }

    // 로그아웃했는데 WS 연결이 남아 있으면 온라인 표시가 계속 켜져 있다. refresh 가 회원당 1행이라
    // 로그아웃도 회원 단위 — 세션 전부 끊는 게 정확히 비례한다. 커밋 후에 끊는 이유는 강퇴와 같다:
    // 롤백됐는데 끊는 역전을 막는다.
    //
    // 다만 이건 보장이 아니라 best-effort 다. 재CONNECT 는 access token 만 보고, 그건 로그아웃
    // 뒤에도 30분 살아 있어 클라이언트가 곧바로 되붙을 수 있다. 1차 방어는 프론트의
    // deactivate() 순서고, 이건 그게 깨졌을 때의 그물이다.
    private void closeSessionsAfterCommit(Long memberId) {
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                webSocketSessionRegistry.closeAll(memberId);
            }
        });
    }
}
