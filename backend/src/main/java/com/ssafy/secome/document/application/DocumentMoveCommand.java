package com.ssafy.secome.document.application;

import java.util.UUID;

/** 문서 이동 입력값. folderId 가 null 이면 폴더 밖 최상위로 올라간다. */
public record DocumentMoveCommand(UUID folderId) {
}
