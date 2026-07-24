package com.ssafy.secome.meeting.application;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingReferenceDocument;
import com.ssafy.secome.meeting.domain.MeetingReferenceDocumentRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ReferenceDocumentService {

    private final MeetingReferenceDocumentRepository referenceDocumentRepository;
    private final MeetingParticipantRepository meetingParticipantRepository;

    @Transactional
    public List<ReferenceDocumentResult> replace(Long meetingId, Long memberId, Set<UUID> documentIds) {
        requireParticipant(meetingId, memberId);

        referenceDocumentRepository.deleteByMeetingId(meetingId);

        List<MeetingReferenceDocument> documents = documentIds.stream()
                .map(documentId -> MeetingReferenceDocument.create(meetingId, documentId))
                .toList();

        return referenceDocumentRepository.saveAll(documents).stream()
                .map(ReferenceDocumentResult::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ReferenceDocumentResult> getDocuments(Long meetingId, Long memberId) {
        requireParticipant(meetingId, memberId);

        return referenceDocumentRepository.findByMeetingId(meetingId).stream()
                .map(ReferenceDocumentResult::from)
                .toList();
    }

    private void requireParticipant(Long meetingId, Long memberId) {
        boolean participant = meetingParticipantRepository.findByMeetingId(meetingId).stream()
                .map(MeetingParticipant::getMemberId)
                .anyMatch(memberId::equals);
        if (!participant) {
            throw new NotMeetingParticipantException(memberId);
        }
    }
}
