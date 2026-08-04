package com.ssafy.secome.folder.application;

import java.util.List;
import java.util.UUID;

/** 폴더 검색 한 건. path 는 최상위부터 이 폴더까지의 이름 배열이며 마지막 원소가 name 과 같다. */
public record FolderSearchResult(
        UUID id,
        String name,
        List<String> path
) {
}
