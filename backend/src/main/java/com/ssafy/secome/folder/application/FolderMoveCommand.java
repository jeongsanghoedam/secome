package com.ssafy.secome.folder.application;

import java.util.UUID;

/** 폴더 이동 입력값. parentId 가 null 이면 최상위로 올라간다. */
public record FolderMoveCommand(UUID parentId) {
}
