package com.ssafy.secome.document.application;

import com.ssafy.secome.global.BusinessException;
import com.ssafy.secome.global.ErrorCode;

import java.util.UUID;

// 해당 프로젝트에 그 문서가 없을 때
public class DocumentNotFoundException extends BusinessException {

    public DocumentNotFoundException(UUID id) {
        super(ErrorCode.DOC_001, "문서 " + id + " 를 찾을 수 없습니다.");
    }
}
