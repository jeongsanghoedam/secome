package com.ssafy.secome.document.application;

import com.ssafy.secome.folder.application.FolderPathSegment;
import java.util.List;

/**
 * 문서 상세 + 그 문서가 놓인 폴더 경로(최상위 → 담긴 폴더 순).
 * 최상위에 있는 문서는 경로가 빈 리스트다.
 */
public record DocumentDetailResult(DocumentResult document, List<FolderPathSegment> folderPath) {
}
