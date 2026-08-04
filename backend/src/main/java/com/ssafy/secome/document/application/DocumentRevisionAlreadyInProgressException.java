package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 같은 회의에 PENDING/PROCESSING 제안이 이미 있을 때 — 중복 잡 생성 방지
public class DocumentRevisionAlreadyInProgressException extends BusinessException {

    public DocumentRevisionAlreadyInProgressException(Long meetingId) {
        super(ErrorCode.REVISION_001, "회의 " + meetingId + " 에 이미 진행 중인 갱신 잡이 있습니다.");
    }
}
