package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 검토하는 사이 다른 사람이 문서를 편집해 원문(originalContent)과 현재 본문이 달라졌을 때
public class DocumentRevisionConflictException extends BusinessException {

    public DocumentRevisionConflictException(Long suggestionId) {
        super(ErrorCode.REVISION_003, "제안 " + suggestionId + " 이 근거한 원문과 현재 문서 내용이 다릅니다.");
    }
}
