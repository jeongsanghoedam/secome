package com.ssafy.secome.auth.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.secome.auth.infrastructure.JwtProvider;
import com.ssafy.secome.global.ErrorResponseWriter;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;

/** 필터는 전역 핸들러 밖이라 공통 형식을 스스로 써야 한다. 그게 지켜지는지 본다. */
class JwtAuthenticationFilterTest {

    private final JwtProvider jwtProvider =
            new JwtProvider("test-secret-key-must-be-at-least-32-bytes-long!!", 60_000L, 120_000L);
    private final JwtAuthenticationFilter filter =
            new JwtAuthenticationFilter(jwtProvider, new ErrorResponseWriter(new ObjectMapper()));

    private MockHttpServletRequest request(String authorization) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/meetings");
        if (authorization != null) {
            request.addHeader("Authorization", authorization);
        }
        return request;
    }

    @Test
    @DisplayName("깨진 토큰은 401 AUTH_001 을 공통 형식으로 내려준다")
    void 깨진_토큰() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("Bearer 깨진.토큰.값"), response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(response.getContentAsString())
                .contains("\"code\":\"AUTH_001\"")
                .contains("\"path\":\"/api/meetings\"");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    @DisplayName("refresh 토큰으로는 인증되지 않는다")
    void 용도가_다른_토큰() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request("Bearer " + jwtProvider.createRefreshToken(1L)), response, new MockFilterChain());

        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
        assertThat(response.getContentAsString()).contains("\"code\":\"AUTH_001\"");
    }

    @Test
    @DisplayName("유효한 access 토큰이면 인증 주체를 채우고 다음으로 넘긴다")
    void 정상_토큰() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request("Bearer " + jwtProvider.createAccessToken(7L)), response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication().getPrincipal()).isEqualTo(7L);
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("토큰이 없으면 그대로 통과시킨다 — 인가는 Security 가 판단한다")
    void 토큰_없음() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request(null), response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }

    @Test
    @DisplayName("/auth/reissue 는 만료된 access 헤더가 실려 와도 검증 없이 체인을 통과한다")
    void reissue_경로는_필터를_건너뛴다() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/reissue");
        request.setServletPath("/auth/reissue");
        request.addHeader("Authorization", "Bearer 깨진.토큰.값");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }

    @Test
    @DisplayName("/auth/logout 은 만료된 access 헤더가 실려 와도 검증 없이 체인을 통과한다")
    void logout_경로는_필터를_건너뛴다() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/auth/logout");
        request.setServletPath("/auth/logout");
        request.addHeader("Authorization", "Bearer 깨진.토큰.값");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(response.getStatus()).isEqualTo(HttpServletResponse.SC_OK);
    }
}
