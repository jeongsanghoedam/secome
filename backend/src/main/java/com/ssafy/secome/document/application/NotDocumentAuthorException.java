package com.ssafy.secome.document.application;

import java.util.UUID;

// 작성자가 아닌 사람이 문서를 수정·삭제하려 할 때
public class NotDocumentAuthorException extends RuntimeException {

    public NotDocumentAuthorException(UUID documentId, Long memberId) {
        super("회원 " + memberId + " 는 문서 " + documentId + " 의 작성자가 아닙니다.");
    }
}
