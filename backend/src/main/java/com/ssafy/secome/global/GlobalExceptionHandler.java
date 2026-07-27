package com.ssafy.secome.global;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.ssafy.secome.document.domain.DocumentCategory;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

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

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.COMMON_001, request);
    }

    // 본문 JSON 자체를 못 읽는 경우(타입 불일치, 잘못된 enum 값, 깨진 JSON).
    // 없으면 Spring 기본 400 이 나가서 공통 형식의 code 가 빠진다.
    // 카테고리 오타는 DOC_003 으로 구분해준다 — 프론트가 "필수값 누락"과 섞이면 안내를 못 한다.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException e,
            HttpServletRequest request
    ) {
        if (isInvalidCategory(e)) {
            return build(ErrorCode.DOC_003, request);
        }
        return build(ErrorCode.COMMON_001, request);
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
