package com.ssafy.secome.meeting.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

/**
 * 커서가 가리키는 발화가 없다.
 *
 * <p>읽는 중에 그 세션이 재변환되면 발화를 지우고 다시 넣으므로 커서가 가리키던 ID 가 사라진다.
 * 조용히 빈 페이지를 주면 대화 로그가 잘린 것을 아무도 모르니, 커서 없이 다시 요청하라고 알린다.
 */
public class TranscriptCursorNotFoundException extends BusinessException {

    public TranscriptCursorNotFoundException(Long cursor) {
        super(ErrorCode.COMMON_001, "커서 " + cursor + " 가 가리키는 발화가 없습니다. 커서 없이 다시 조회해주세요.");
    }
}
