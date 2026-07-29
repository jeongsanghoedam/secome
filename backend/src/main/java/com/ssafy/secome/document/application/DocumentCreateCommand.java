package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentCategory;
import java.util.UUID;

public record DocumentCreateCommand(
        DocumentCategory category,
        String title,
        String content,
        Long meetingId,
        UUID folderId
) {
}
