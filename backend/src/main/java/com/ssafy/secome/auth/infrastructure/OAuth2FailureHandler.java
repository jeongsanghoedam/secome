package com.ssafy.secome.auth.infrastructure;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.SimpleUrlAuthenticationFailureHandler;
import org.springframework.stereotype.Component;

/**
 * 기본 동작은 /login 으로 리다이렉트인데 그 경로는 인증이 필요해서 401 이 된다.
 * 원인을 알 수 없는 실패가 되지 않도록 직접 처리한다.
 */
@Slf4j
@Component
public class OAuth2FailureHandler extends SimpleUrlAuthenticationFailureHandler {

    @Value("${frontend.failure-url}")
    private String frontendFailureUrl;

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception
    ) throws IOException {
        log.warn("소셜 로그인 실패", exception);

        // 예외 메시지는 내부 정보가 섞일 수 있어 URL 에 싣지 않는다.
        getRedirectStrategy().sendRedirect(request, response, frontendFailureUrl);
    }
}
