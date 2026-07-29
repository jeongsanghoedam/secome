package com.ssafy.secome.folder.domain;

import java.util.UUID;

/**
 * 트리를 엮는 데 필요한 최소 필드만 담는 조회 전용 표현.
 * 트리 응답은 이름과 계층만 쓰므로 엔티티를 통째로 읽지 않는다.
 */
public record FolderTreeNode(UUID id, UUID parentId, String name) {
}
