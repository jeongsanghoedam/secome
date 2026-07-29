package com.ssafy.secome.auth.infrastructure;

import com.ssafy.secome.auth.application.RefreshTokenStore;
import com.ssafy.secome.auth.presentation.RefreshTokenCookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
@RequiredArgsConstructor
public class OAuth2SuccessHandler extends SimpleUrlAuthenticationSuccessHandler {

    private final JwtProvider jwtProvider;
    private final RefreshTokenStore refreshTokenStore;
    private final RefreshTokenCookie refreshTokenCookie;

    @Value("${frontend.redirect-url}")
    private String frontendRedirectUrl;

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication
    ) throws IOException {
        OAuthPrincipal principal = (OAuthPrincipal) authentication.getPrincipal();
        Long memberId = principal.memberId();

        String accessToken = jwtProvider.createAccessToken(memberId);
        String refreshToken = refreshTokenStore.issueFor(memberId); // 저장 + 원문 획득

        response.addHeader(HttpHeaders.SET_COOKIE, refreshTokenCookie.of(refreshToken).toString());

        // refresh 는 쿠키로만 내려간다 — URL/로그/Referer 노출을 없애려고 쿠키로 옮기는 것이므로
        // 쿼리에 남기지 않는다. access 는 프론트가 아직 콜백에서 읽고 있어 그대로 쿼리에 남긴다.
        String redirectUrl = UriComponentsBuilder.fromUriString(frontendRedirectUrl)
                .queryParam("accessToken", accessToken)
                .build().toUriString();

        getRedirectStrategy().sendRedirect(request, response, redirectUrl);
    }
}
