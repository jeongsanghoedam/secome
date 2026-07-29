package com.ssafy.secome.global;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;

/**
 * DispatcherServlet 바깥(필터, Security 의 인증·인가 핸들러)에서 오류 응답을 낼 때 쓴다.
 * 거기서는 {@code @RestControllerAdvice} 가 닿지 않아 응답을 직접 써야 한다.
 *
 * <p>로그 규칙은 {@link GlobalExceptionHandler} 와 같다 — 4xx 는 한 줄, 5xx 는 원인을 아는
 * 호출부가 스택트레이스와 함께 남긴다.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ErrorResponseWriter {

    private final ObjectMapper objectMapper;

    public void write(HttpServletRequest request, HttpServletResponse response, ErrorCode errorCode)
            throws IOException {
        if (!errorCode.getStatus().is5xxServerError()) {
            log.warn("{} {} → {} {}", request.getMethod(), request.getRequestURI(),
                    errorCode.getStatus().value(), errorCode.getCode());
        }
        response.setStatus(errorCode.getStatus().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        objectMapper.writeValue(response.getWriter(), ErrorResponse.of(errorCode, request.getRequestURI()));
    }
}
