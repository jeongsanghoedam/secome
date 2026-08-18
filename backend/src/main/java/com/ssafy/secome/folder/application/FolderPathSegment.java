package com.ssafy.secome.folder.application;

import java.util.UUID;

/**
 * 경로 한 칸. 이름만 있는 {@code List<String>} 경로(FolderSearchResult)와 달리 id 를 함께 준다 —
 * 화면이 경로 조각마다 그 폴더로 가는 링크를 걸어야 하기 때문이다.
 */
public record FolderPathSegment(UUID id, String name) {
}
