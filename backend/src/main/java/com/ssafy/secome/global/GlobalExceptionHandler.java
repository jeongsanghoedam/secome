package com.ssafy.secome.global;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.ssafy.secome.document.domain.DocumentCategory;
import jakarta.servlet.http.HttpServletRequest;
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
        return build(e.getErrorCode(), request);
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
        // multipart 상한(spring.servlet.multipart.max-file-size)을 넘으면
        // ResponseEntityExceptionHandler 가 MaxUploadSizeExceededException 을 413 으로 바꿔
        // 여기로 보낸다. 매핑이 없으면 우리 ErrorResponse 형식이 아닌 응답이 나간다.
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

    private ResponseEntity<ErrorResponse> build(
            ErrorCode errorCode,
            HttpServletRequest request
    ) {
        if (!errorCode.getStatus().is5xxServerError()) {
            log.warn("{} {} → {} {}", request.getMethod(), request.getRequestURI(),
                    errorCode.getStatus().value(), errorCode.getCode());
        }
        return ResponseEntity.status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, request.getRequestURI()));
    }
}
