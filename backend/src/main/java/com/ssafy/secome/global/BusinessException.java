package com.ssafy.secome.global;

import java.time.Duration;
import java.util.Optional;
import lombok.Getter;

/**
 * 이 애플리케이션이 스스로 던지는 예외의 뿌리. 자기 {@link ErrorCode} 를 들고 다니므로
 * {@link GlobalExceptionHandler} 는 타입을 알 필요가 없다.
 *
 * <p>이 타입이 아닌 예외가 핸들러에 도달했다면 경계 어딘가에서 변환이 빠진 것이다 — 버그다.
 * 자세한 규칙은 {@code docs/adr/0010-exception-boundary-and-ceiling.md} 참고.
 */
@Getter
public abstract class BusinessException extends RuntimeException {

    private final ErrorCode errorCode;

    protected BusinessException(ErrorCode errorCode) {
        this(errorCode, errorCode.getMessage());
    }

    /**
     * 로그에 남길 맥락(어떤 ID였는지)이 있을 때. 응답 메시지는 항상 {@code errorCode} 쪽을 쓴다.
     *
     * <p><b>이 문자열은 실제로 로그에 나간다</b> ({@link GlobalExceptionHandler} 가 4xx 한 줄에
     * 붙인다). 비밀이 될 수 있는 값 — 토큰, 서명, 유효한 초대 코드 — 을 넣지 않는다. 사용자가
     * 보낸 자유 텍스트도 넣지 않는다. 길이에 상한이 없어 로그 한 줄이 통째로 커진다.
     */
    protected BusinessException(ErrorCode errorCode, String message) {
        super(message);
        this.errorCode = errorCode;
    }

    /**
     * 언제 다시 오면 되는지 아는 예외는 이걸 재정의한다. {@link GlobalExceptionHandler} 가
     * {@code Retry-After} 헤더로 옮긴다. 기본값은 "모른다" 다.
     *
     * <p>HTTP 개념이 예외에 있어도 되는 이유는 이미 {@link ErrorCode} 로 {@code HttpStatus} 를
     * 들고 다니기 때문이다. 이것만 모르는 척할 이유가 없다. 대신 이렇게 두면 핸들러가 어느 도메인
     * 예외 타입도 import 하지 않는다 — "타입별 매핑이 여기 있으면 안 된다" 는 규칙이 유지된다.
     */
    public Optional<Duration> retryAfter() {
        return Optional.empty();
    }

    /** 경계에서 외부 예외를 변환할 때. 원인의 스택트레이스를 잃지 않는다. */
    protected BusinessException(ErrorCode errorCode, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
    }
}
