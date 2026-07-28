package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

import java.util.UUID;

// 작성자가 아닌 사람이 문서를 수정·삭제하려 할 때
public class NotDocumentAuthorException extends BusinessException {

    public NotDocumentAuthorException(UUID id, Long memberId) {
        super(ErrorCode.DOC_002, "회원 " + memberId + " 는 문서 " + id + " 의 작성자가 아닙니다.");
    }
}
