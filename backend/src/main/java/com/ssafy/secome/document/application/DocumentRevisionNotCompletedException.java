package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// COMPLETED가 아닌 제안을 apply/reject 하려 할 때 (아직 처리 중이거나 이미 적용/거절/실패됨)
public class DocumentRevisionNotCompletedException extends BusinessException {

    public DocumentRevisionNotCompletedException(Long suggestionId) {
        super(ErrorCode.REVISION_002, "제안 " + suggestionId + " 은 아직 완료되지 않았거나 이미 처리됐습니다.");
    }
}
