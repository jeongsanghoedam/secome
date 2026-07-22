package com.ssafy.secome.document.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum DocumentCategory {

    PLANNING("기획 문서"),
    MEETING_NOTE("회의록"),
    SPECIFICATION("명세서"),
    RETROSPECTIVE("회고"),
    OTHER("기타");

    private final String description;
}
