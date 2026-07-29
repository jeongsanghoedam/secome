package com.ssafy.secome.auth.application;

import com.ssafy.secome.auth.domain.RefreshToken;
import com.ssafy.secome.auth.domain.RefreshTokenRepository;
import com.ssafy.secome.auth.infrastructure.JwtProvider;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RefreshTokenStore {

    private final RefreshTokenRepository repository;
    private final JwtProvider jwtProvider;

    /**
     * 로그인·리이슈 공통: memberId 로 새 refresh 를 발급·저장하고 그 원문을 돌려준다.
     * 회원당 refresh 1개(member_id UNIQUE) — 있으면 회전, 없으면 새로 발급한다.
     */
    @Transactional
    public String issueFor(Long memberId) {
        String raw = jwtProvider.createRefreshToken(memberId);
        Instant expiresAt = jwtProvider.getRefreshTokenExpiry();
        repository.findByMemberId(memberId)
                .ifPresentOrElse(
                        token -> token.rotate(raw, expiresAt),
                        () -> repository.save(RefreshToken.issue(memberId, raw, expiresAt)));
        return raw;
    }
}
