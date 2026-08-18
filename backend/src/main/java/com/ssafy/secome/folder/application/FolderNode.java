package com.ssafy.secome.folder.application;

import java.util.UUID;

/** 다른 도메인이 트리를 엮을 때 쓰는 폴더 한 칸. folder 의 엔티티를 밖으로 내보내지 않기 위한 표현. */
public record FolderNode(UUID id, UUID parentId, String name) {
}
