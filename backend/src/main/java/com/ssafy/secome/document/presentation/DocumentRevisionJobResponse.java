package com.ssafy.secome.document.presentation;

import java.util.List;

public record DocumentRevisionJobResponse(List<Long> suggestionIds) {

    public static DocumentRevisionJobResponse from(List<Long> suggestionIds) {
        return new DocumentRevisionJobResponse(suggestionIds);
    }
}
