package com.ssafy.secome.auth.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.auth.application.RefreshTokenStore;
import com.ssafy.secome.auth.presentation.RefreshTokenCookie;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseCookie;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class OAuth2SuccessHandlerTest {

    @Mock
    private JwtProvider jwtProvider;

    @Mock
    private RefreshTokenStore refreshTokenStore;

    @Mock
    private RefreshTokenCookie refreshTokenCookie;

    @InjectMocks
    private OAuth2SuccessHandler oAuth2SuccessHandler;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(oAuth2SuccessHandler, "frontendRedirectUrl", "http://localhost:5173/oauth/callback");
    }

    @Test
    @DisplayName("로그인 성공 시 refresh 는 쿠키로만 내려가고 URL 에는 access 만 남는다")
    void 로그인_성공() throws Exception {
        OAuthPrincipal principal = OAuthPrincipal.of(1L, Map.of());
        Authentication authentication = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        given(jwtProvider.createAccessToken(1L)).willReturn("new-access");
        given(refreshTokenStore.issueFor(1L)).willReturn("new-refresh");
        given(refreshTokenCookie.of("new-refresh")).willReturn(
                ResponseCookie.from("refreshToken", "new-refresh").httpOnly(true).build());

        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        oAuth2SuccessHandler.onAuthenticationSuccess(request, response, authentication);

        assertThat(response.getRedirectedUrl())
                .contains("accessToken=new-access")
                .doesNotContain("refreshToken=");
        assertThat(response.getHeader("Set-Cookie")).contains("HttpOnly", "new-refresh");
        verify(refreshTokenStore).issueFor(1L);
    }
}
