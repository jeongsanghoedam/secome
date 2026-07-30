package com.ssafy.secome.auth.presentation;

import com.ssafy.secome.auth.infrastructure.JwtProvider;
import com.ssafy.secome.global.ErrorCode;
import com.ssafy.secome.global.ErrorResponseWriter;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

@Slf4j
@RequiredArgsConstructor
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private final JwtProvider jwtProvider;
    private final ErrorResponseWriter errorResponseWriter;

    /**
     * 우리 access 토큰이 아닌 Authorization 헤더가 오는 자리들. permitAll 은 인가만 열 뿐 이
     * 커스텀 필터는 막지 못하므로 여기서 직접 뺀다.
     *
     * <ul>
     *   <li>{@code /auth/reissue}, {@code /auth/logout} — access 가 만료된 상태에서 부르는
     *       요청이라, 프론트가 다른 요청과 똑같이 헤더를 붙여 보내면 이 필터가 만료 access 를
     *       만나 컨트롤러 도달 전에 체인을 끊어 버린다.
     *   <li>{@code /webhooks/livekit} — LiveKit 이 자기 서명 토큰을 Authorization 에 담아 보낸다.
     *       지금은 {@code Bearer } 접두어가 없어 우연히 통과하지만, 그 접두어 하나에 기대면
     *       LiveKit 이 형식을 바꾸는 순간 웹훅 전체가 401 로 조용히 죽는다.
     * </ul>
     */
    private static final Set<String> UNFILTERED_PATHS =
            Set.of("/auth/reissue", "/auth/logout", "/webhooks/livekit");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return UNFILTERED_PATHS.contains(request.getServletPath());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String token = resolveToken(request);
        if (token != null) {
            try {
                Long memberId = jwtProvider.getMemberIdFromAccessToken(token);
                UsernamePasswordAuthenticationToken authentication =
                        new UsernamePasswordAuthenticationToken(memberId, null, List.of());
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (JwtException e) {
                errorResponseWriter.write(request, response, ErrorCode.AUTH_001);
                return;
            } catch (RuntimeException e) {
                // 인증 실패가 아니라 서버 버그다. 401 로 위장하면 원인을 찾을 수 없다.
                log.error("인증 필터에서 예상치 못한 예외: {} {}",
                        request.getMethod(), request.getRequestURI(), e);
                errorResponseWriter.write(request, response, ErrorCode.COMMON_500);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private String resolveToken(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        if (StringUtils.hasText(bearer) && bearer.startsWith("Bearer ")) {
            return bearer.substring(7);
        }
        return null;
    }
}
