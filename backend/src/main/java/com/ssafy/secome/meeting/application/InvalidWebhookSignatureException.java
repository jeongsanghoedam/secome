package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 녹음 완료 소식이 검증을 통과하지 못했다. 이 경로는 사용자 인증을 거치지 않으므로 검증이
 * 유일한 방어선이다.
 *
 * <p>서명 불일치와 본문 파싱 실패를 나누지 않는다. 둘을 갈라내려면 SDK 가 쓰는 JWT 라이브러리
 * 타입을 이 코드가 알아야 하는데, 그 라이브러리가 바뀌면 서명 실패가 조용히 5xx 로 샌다.
 * 무엇이 실패했는지는 잡는 자리에서 cause 를 로그에 실어 구분한다.
 */
public class InvalidWebhookSignatureException extends BusinessException {

    public InvalidWebhookSignatureException(String message) {
        super(ErrorCode.MEETING_013, message);
    }

    public InvalidWebhookSignatureException(Throwable cause) {
        super(ErrorCode.MEETING_013, "녹음 웹훅을 신뢰할 수 없습니다.", cause);
    }
}
