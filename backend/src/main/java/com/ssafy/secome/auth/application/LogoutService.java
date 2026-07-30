package com.ssafy.secome.auth.application;

import com.ssafy.secome.auth.domain.RefreshToken;
import com.ssafy.secome.auth.domain.RefreshTokenRepository;
import com.ssafy.secome.auth.infrastructure.JwtProvider;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class LogoutService {

    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository repository;

    /** 저장된 refresh 를 지운다. 저장행 없음/위조/불일치는 AUTH_003. 만료 refresh 만 관대 처리(쿠키만 만료). */
    @Transactional
    public void logout(String rawRefreshToken) {
        Long memberId;
        try {
            memberId = jwtProvider.getMemberIdFromRefreshToken(rawRefreshToken);
        } catch (ExpiredJwtException e) {
            return; // 만료 refresh 는 이미 죽은 세션 — 쿠키만 만료시키고 끝(다음 로그인 UPSERT 로 덮임)
        } catch (JwtException e) {
            throw new RefreshTokenInvalidException(); // AUTH_003: 위조 / typ 불일치
        }

        RefreshToken stored = repository.findByMemberId(memberId)
                .orElseThrow(RefreshTokenInvalidException::new); // AUTH_003: 저장행 없음
        if (!stored.matches(rawRefreshToken)) {
            throw new RefreshTokenInvalidException(); // AUTH_003: 저장값 불일치(스테일 토큰)
        }
        repository.deleteByMemberId(memberId);
    }
}
