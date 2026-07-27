package com.ssafy.secome.document.application;

import com.ssafy.secome.document.domain.DocumentCategory;

public record DocumentUpdateCommand(DocumentCategory category, String title, String content) {
}
