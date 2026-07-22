package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingReferenceDocument;
import com.ssafy.secome.meeting.domain.MeetingReferenceDocumentRepository;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReferenceDocumentServiceTest {

    @Mock
    private MeetingReferenceDocumentRepository referenceDocumentRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @InjectMocks
    private ReferenceDocumentService referenceDocumentService;

    @Test
    @DisplayName("참가자가 교체하면 기존 문서를 삭제하고 새로 저장한다")
    void 교체_저장() {
        UUID documentId = UUID.randomUUID();
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
        given(referenceDocumentRepository.saveAll(any()))
                .willReturn(List.of(MeetingReferenceDocument.create(10L, documentId)));

        List<ReferenceDocumentResult> results = referenceDocumentService.replace(10L, 1L, Set.of(documentId));

        verify(referenceDocumentRepository).deleteByMeetingId(10L);
        assertThat(results).extracting(ReferenceDocumentResult::documentId).containsExactly(documentId);
    }

    @Test
    @DisplayName("참가자가 아니면 교체 시 예외")
    void 교체_권한없음() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));

        assertThatThrownBy(() -> referenceDocumentService.replace(10L, 99L, Set.of(UUID.randomUUID())))
                .isInstanceOf(NotMeetingParticipantException.class);
    }

    @Test
    @DisplayName("빈 목록으로 교체하면 기존 문서를 지우고 빈 결과를 반환한다")
    void 빈목록_교체() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));
        given(referenceDocumentRepository.saveAll(any())).willReturn(List.of());

        List<ReferenceDocumentResult> results = referenceDocumentService.replace(10L, 1L, Set.of());

        verify(referenceDocumentRepository).deleteByMeetingId(10L);
        assertThat(results).isEmpty();
    }

    @Test
    @DisplayName("참가자가 조회하면 회의별 문서를 반환한다")
    void 조회() {
        UUID documentId = UUID.randomUUID();
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.participant(10L, 1L)));
        given(referenceDocumentRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingReferenceDocument.create(10L, documentId)));

        List<ReferenceDocumentResult> results = referenceDocumentService.getDocuments(10L, 1L);

        assertThat(results).extracting(ReferenceDocumentResult::documentId).containsExactly(documentId);
    }

    @Test
    @DisplayName("참가자가 아니면 조회 시 예외")
    void 조회_권한없음() {
        given(meetingParticipantRepository.findByMeetingId(10L))
                .willReturn(List.of(MeetingParticipant.host(10L, 1L)));

        assertThatThrownBy(() -> referenceDocumentService.getDocuments(10L, 99L))
                .isInstanceOf(NotMeetingParticipantException.class);
    }
}
