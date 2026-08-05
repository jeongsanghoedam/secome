package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * AI 초안을 문서 본문으로 옮겼더니 남는 내용이 없을 때.
 *
 * <p>AI 가 {@code # 제목} 한 줄만 돌려준 경우다. 제목은 문서 title 로 따로 저장돼 본문에서
 * 지워지므로, 응답 자체는 비어 있지 않아 호출 경계의 검증(빈 content)을 통과한다. 변환해 봐야
 * 알 수 있어 여기서 막는다.
 *
 * <p>빈 문서를 남기느니 실패로 알린다 — 사용자는 재시도할 수 있고, 저장된 것은 없다.
 * {@code AiServerCommunicationException} 을 쓰지 않는 것은 그 클래스가 {@code ai/infrastructure}
 * 에 있어, 이걸 던지려면 application 이 다른 도메인의 infrastructure 를 import 해야 하기
 * 때문이다(AGENTS.md 규칙 1). 응답 코드는 {@code COMMON_500} 으로 같다.
 */
public class EmptyDraftContentException extends BusinessException {

    public EmptyDraftContentException(String title) {
        super(ErrorCode.COMMON_500, "초안 \"" + title + "\" 의 본문이 변환 후 비었습니다.");
    }
}
