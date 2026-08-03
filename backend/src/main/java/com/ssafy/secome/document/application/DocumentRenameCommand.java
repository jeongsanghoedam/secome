package com.ssafy.secome.document.application;

/** 문서 이름 변경 입력값. 제목만 바꾼다. */
public record DocumentRenameCommand(String title) {
}
