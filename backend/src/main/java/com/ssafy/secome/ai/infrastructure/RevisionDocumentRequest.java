package com.ssafy.secome.ai.infrastructure;

import java.util.List;

// POST /ai/documents/revision-document 요청 (ai/docs/API.md 4.5)
public record RevisionDocumentRequest(String meetingNote, List<String> documentTitles) {
}
