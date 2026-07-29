package com.ssafy.secome.folder.application;

import java.util.UUID;

/** 폴더 생성 입력값. parentId 가 null 이면 최상위 폴더가 된다. */
public record FolderCreateCommand(String name, UUID parentId) {
}
