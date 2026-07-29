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
public class TokenReissueService {

    private final JwtProvider jwtProvider;
    private final RefreshTokenRepository repository;
    private final RefreshTokenStore store;

    @Transactional
    public TokenReissueResult reissue(String rawRefreshToken) {
        Long memberId = memberIdOf(rawRefreshToken);

        RefreshToken stored = repository.findByMemberId(memberId)
                .orElseThrow(RefreshTokenInvalidException::new);
        if (!stored.matches(rawRefreshToken)) {
            throw new RefreshTokenInvalidException();
        }

        String rotatedRefresh = store.issueFor(memberId);
        String newAccess = jwtProvider.createAccessToken(memberId);
        return new TokenReissueResult(newAccess, rotatedRefresh, jwtProvider.getAccessTokenExpirySeconds());
    }

    // jjwt 예외를 에러코드로 번역. JwtAuthenticationFilter 가 이미 쓰는 패턴을 한 레이어 안에서 반복.
    private Long memberIdOf(String rawRefreshToken) {
        try {
            return jwtProvider.getMemberIdFromRefreshToken(rawRefreshToken);
        } catch (ExpiredJwtException e) {
            throw new RefreshTokenExpiredException();
        } catch (JwtException e) {
            throw new RefreshTokenInvalidException();
        }
    }
}
