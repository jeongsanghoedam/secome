package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

// 제안이 없거나, 있어도 다른 프로젝트 소속일 때(문서와 같은 "못 찾은 것처럼" 관례)
public class DocumentRevisionSuggestionNotFoundException extends BusinessException {

    public DocumentRevisionSuggestionNotFoundException(Long suggestionId) {
        super(ErrorCode.REVISION_004, "제안 " + suggestionId + " 을 찾을 수 없습니다.");
    }
}
