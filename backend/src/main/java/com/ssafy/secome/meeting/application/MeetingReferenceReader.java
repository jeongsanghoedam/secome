package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingReferenceDocumentRepository;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 다른 도메인이 meeting 에서 읽는 것을 담는 창구. 필요한 것이 생기면 좁은 메서드를 하나씩 추가한다.
 */
@Component
@RequiredArgsConstructor
public class MeetingReferenceReader {

    private final MeetingReferenceDocumentRepository meetingReferenceDocumentRepository;

    public boolean isReferencedByMeeting(UUID documentId) {
        return meetingReferenceDocumentRepository.existsByDocumentId(documentId);
    }
}
