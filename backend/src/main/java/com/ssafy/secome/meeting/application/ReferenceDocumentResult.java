package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingReferenceDocument;
import java.util.UUID;

public record ReferenceDocumentResult(UUID documentId) {

    public static ReferenceDocumentResult from(MeetingReferenceDocument document) {
        return new ReferenceDocumentResult(document.getDocumentId());
    }
}
