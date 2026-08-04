package com.ssafy.secome.folder.application;

/** 폴더 이름 변경 입력값. 위치는 건드리지 않는다 — 이동은 {@link FolderMoveCommand} 를 쓴다. */
public record FolderRenameCommand(String name) {
}
