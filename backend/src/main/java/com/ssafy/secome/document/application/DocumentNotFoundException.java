package com.ssafy.secome.document.application;

import java.util.UUID;

// 해당 프로젝트에 그 문서가 없을 때
public class DocumentNotFoundException extends RuntimeException {

    public DocumentNotFoundException(UUID documentId) {
        super("문서 " + documentId + " 를 찾을 수 없습니다.");
    }
}
