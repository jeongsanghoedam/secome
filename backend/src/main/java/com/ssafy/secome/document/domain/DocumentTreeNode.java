package com.ssafy.secome.document.domain;

import java.util.UUID;

/**
 * 트리를 엮는 데 필요한 최소 필드만 담는 조회 전용 표현.
 * 트리 응답은 제목과 소속 폴더만 쓰므로, 엔티티를 통째로 읽어 content(TEXT) 까지 끌고 오지 않는다.
 */
public record DocumentTreeNode(UUID id, String title, UUID folderId) {
}
