package com.ssafy.secome.global;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.ssafy.secome.document.domain.DocumentCategory;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    // 도메인 예외는 자기 ErrorCode 를 들고 온다. 타입별 매핑이 여기 있으면 안 된다.
    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<ErrorResponse> handleBusiness(
            BusinessException e,
            HttpServletRequest request
    ) {
        if (e.getErrorCode().getStatus().is5xxServerError()) {
            log.error("서버 오류로 변환된 예외: {} {}", request.getMethod(), request.getRequestURI(), e);
        }
        ResponseEntity<ErrorResponse> response = build(e.getErrorCode(), request, contextOf(e));
        return e.retryAfter()
                .map(retryAfter -> withRetryAfter(response, retryAfter))
                .orElse(response);
    }

    /**
     * RFC 9110 의 {@code delta-seconds} 는 정수다.
     *
     * <p><b>올림한다.</b> 내림하면 클라이언트가 아직 풀리지 않은 시각에 다시 와서 429 를 한 번 더
     * 받는다. 0 은 "지금 바로" 로 읽히므로 최소 1 초를 준다.
     */
    private ResponseEntity<ErrorResponse> withRetryAfter(
            ResponseEntity<ErrorResponse> response,
            Duration retryAfter
    ) {
        long seconds = Math.max(1, (retryAfter.toMillis() + 999) / 1000);
        return ResponseEntity.status(response.getStatusCode())
                .header(HttpHeaders.RETRY_AFTER, String.valueOf(seconds))
                .body(response.getBody());
    }

    // Spring MVC 의 프로토콜 Exception 외의 예상치 못한 예외를 다룸
    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ErrorResponse> handleUnexpected(
            RuntimeException e,
            HttpServletRequest request
    ) {
        log.error("알 수 없는 예외가 발생했습니다: {} {}",
                request.getMethod(), request.getRequestURI(), e);
        return build(ErrorCode.COMMON_500, request);
    }

    // Spring MVC 의 프로토콜 Exception을 다룸
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception e,
            Object body,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request
    ) {
        HttpServletRequest httpRequest = ((ServletWebRequest) request).getRequest();

        if (status.is5xxServerError()) {
            log.error("Spring MVC 예외가 {} 로 변환됐습니다: {} {}",
                    status.value(), httpRequest.getMethod(), httpRequest.getRequestURI(), e);
        }

        // 카테고리 오타는 DOC_003 으로 구분해준다 — 프론트가 "필수값 누락"과 섞이면 안내를 못 한다.
        // TODO: enum 검사하는 어노테이션을 만들고 제거
        if (e instanceof HttpMessageNotReadableException readError && isInvalidCategory(readError)) {
            return toObjectResponse(build(ErrorCode.DOC_003, httpRequest));
        }

        ErrorCode resolved = resolveErrorCode(status);
        if (resolved == null) {
            if (!status.is5xxServerError()) {
                log.warn("매핑되지 않은 상태로 응답합니다: {} {} → {}",
                        httpRequest.getMethod(), httpRequest.getRequestURI(), status.value());
            }
            return super.handleExceptionInternal(e, body, headers, status, request);
        }
        return toObjectResponse(build(resolved, httpRequest));
    }

    private ResponseEntity<Object> toObjectResponse(ResponseEntity<ErrorResponse> response) {
        return new ResponseEntity<>(response.getBody(), response.getStatusCode());
    }

    private ErrorCode resolveErrorCode(HttpStatusCode status) {
        if (status.value() == 400) return ErrorCode.COMMON_001;
        if (status.value() == 401) return ErrorCode.COMMON_002;
        if (status.value() == 403) return ErrorCode.COMMON_003;
        if (status.value() == 404) return ErrorCode.COMMON_004;
        if (status.value() == 405) return ErrorCode.COMMON_005;
        if (status.value() == 413) return ErrorCode.COMMON_006;
        if (status.value() == 500) return ErrorCode.COMMON_500;
        return null;
    }

    // Jackson 이 도메인 코드보다 먼저 던져서 실어 보낼 도메인 예외가 없다.
    // global 에 남는 유일한 도메인 의존이다.
    private boolean isInvalidCategory(HttpMessageNotReadableException e) {
        return e.getCause() instanceof InvalidFormatException cause
                && cause.getTargetType() == DocumentCategory.class;
    }

    /**
     * 예외가 조립해 온 맥락(어떤 ID 였는지). {@link BusinessException} 의 두 번째 인자다.
     *
     * <p>1-인자 생성자를 쓴 예외는 message 가 {@link ErrorCode} 의 문구와 같다 — 코드 옆에 같은
     * 말을 한 번 더 찍을 이유가 없다.
     */
    private String contextOf(BusinessException e) {
        String message = e.getMessage();
        if (message == null || message.equals(e.getErrorCode().getMessage())) {
            return "";
        }
        return message;
    }

    /**
     * Spring MVC 프로토콜 예외 경로. <b>프레임워크 메시지는 싣지 않는다.</b>
     *
     * <p>{@code MethodArgumentNotValidException.getMessage()} 는 거부된 값을 그대로 담는다.
     * 그걸 로그에 실으면 길이 상한을 넘겨 거절된 요청 본문이 통째로 로그에 남는다.
     */
    private ResponseEntity<ErrorResponse> build(
            ErrorCode errorCode,
            HttpServletRequest request
    ) {
        return build(errorCode, request, "");
    }

    // 4xx 는 스택트레이스를 남기지 않는다 — 정상적인 거절이라 소음이 된다. 대신 예외가 들고 온
    // 맥락을 한 줄에 붙인다. 이게 없으면 "429 가 몇 번 찍혔는지" 는 보이지만 "누가" 는 안 보인다.
    private ResponseEntity<ErrorResponse> build(
            ErrorCode errorCode,
            HttpServletRequest request,
            String context
    ) {
        if (!errorCode.getStatus().is5xxServerError()) {
            log.warn("{} {} → {} {}{}", request.getMethod(), request.getRequestURI(),
                    errorCode.getStatus().value(), errorCode.getCode(),
                    context.isEmpty() ? "" : " — " + context);
        }
        return ResponseEntity.status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, request.getRequestURI()));
    }
}
