package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;
import java.util.UUID;

// 회의 참고 문서로 등록된 문서를 지우려 할 때. FK 위반으로 500 이 나기 전에 막는다.
public class DocumentReferencedByMeetingException extends BusinessException {

    public DocumentReferencedByMeetingException(UUID id) {
        super(ErrorCode.DOC_005, "문서 " + id + " 는 회의 참고 문서로 등록되어 있어 삭제할 수 없습니다.");
    }
}
