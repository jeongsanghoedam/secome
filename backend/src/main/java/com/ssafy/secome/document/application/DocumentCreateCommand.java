package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentCategory;

public record DocumentCreateCommand(DocumentCategory category, String title, String content, Long meetingId) {
}
