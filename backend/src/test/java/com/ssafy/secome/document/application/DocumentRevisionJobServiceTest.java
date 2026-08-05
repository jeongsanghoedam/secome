package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.minutes.application.MeetingMinutesNotFoundException;
import com.ssafy.secome.minutes.application.MeetingMinutesResult;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentRevisionJobServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final Long REQUESTER_ID = 10L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID LONG_DOCUMENT_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @Mock
    private MeetingMinutesService meetingMinutesService;

    @Mock
    private DocumentRevisionProcessor documentRevisionProcessor;

    @InjectMocks
    private DocumentRevisionJobService documentRevisionJobService;

    @Test
    @DisplayName("정상 문서는 PENDING 제안으로 저장하고 프로세서에 위임한다")
    void 잡_생성_성공() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(suggestionRepository.existsByMeetingIdAndStatusIn(any(), any())).willReturn(false);
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document(DOCUMENT_ID, "본문")));
        given(suggestionRepository.saveAll(any())).willAnswer(invocation -> invocation.getArgument(0));

        List<Long> result = documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID, new DocumentRevisionJobCreateCommand(List.of(DOCUMENT_ID)));

        assertThat(result).hasSize(1);
        ArgumentCaptor<List<DocumentRevisionSuggestion>> captor = ArgumentCaptor.forClass(List.class);
        verify(suggestionRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getStatus()).isEqualTo(RevisionStatus.PENDING);
        verify(documentRevisionProcessor, times(1)).process(any());
    }

    @Test
    @DisplayName("본문이 20000자를 넘는 문서는 즉시 FAILED로 만들고 프로세서를 부르지 않는다")
    void 잡_생성_본문_초과() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(suggestionRepository.existsByMeetingIdAndStatusIn(any(), any())).willReturn(false);
        given(documentRepository.findById(LONG_DOCUMENT_ID))
                .willReturn(Optional.of(document(LONG_DOCUMENT_ID, "a".repeat(20_001))));
        given(suggestionRepository.saveAll(any())).willAnswer(invocation -> invocation.getArgument(0));

        documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID,
                new DocumentRevisionJobCreateCommand(List.of(LONG_DOCUMENT_ID)));

        ArgumentCaptor<List<DocumentRevisionSuggestion>> captor = ArgumentCaptor.forClass(List.class);
        verify(suggestionRepository).saveAll(captor.capture());
        assertThat(captor.getValue().get(0).getStatus()).isEqualTo(RevisionStatus.FAILED);
        assertThat(captor.getValue().get(0).getFailureReason()).contains("20000자");
        verify(documentRevisionProcessor, never()).process(any());
    }

    @Test
    @DisplayName("긴 문서와 정상 문서가 섞이면 정상 문서만 프로세서로 넘어간다")
    void 잡_생성_일부만_초과() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(suggestionRepository.existsByMeetingIdAndStatusIn(any(), any())).willReturn(false);
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document(DOCUMENT_ID, "본문")));
        given(documentRepository.findById(LONG_DOCUMENT_ID))
                .willReturn(Optional.of(document(LONG_DOCUMENT_ID, "a".repeat(20_001))));
        given(suggestionRepository.saveAll(any())).willAnswer(invocation -> invocation.getArgument(0));

        documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID,
                new DocumentRevisionJobCreateCommand(List.of(DOCUMENT_ID, LONG_DOCUMENT_ID)));

        verify(documentRevisionProcessor, times(1)).process(any());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 회의록 조회도 하지 않고 막힌다")
    void 잡_생성_멤버_아님() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID, new DocumentRevisionJobCreateCommand(List.of(DOCUMENT_ID))))
                .isInstanceOf(NotProjectMemberException.class);

        verifyNoInteractions(
                meetingMinutesService, suggestionRepository, documentRepository, documentRevisionProcessor);
    }

    @Test
    @DisplayName("회의록이 없으면 MeetingMinutesNotFoundException이 그대로 전파된다")
    void 잡_생성_회의록_없음() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID))
                .willThrow(new MeetingMinutesNotFoundException(MEETING_ID));

        assertThatThrownBy(() -> documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID, new DocumentRevisionJobCreateCommand(List.of(DOCUMENT_ID))))
                .isInstanceOf(MeetingMinutesNotFoundException.class);

        verifyNoInteractions(suggestionRepository, documentRepository, documentRevisionProcessor);
    }

    @Test
    @DisplayName("같은 회의에 이미 진행 중인 잡이 있으면 409")
    void 잡_생성_이미_진행중() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(suggestionRepository.existsByMeetingIdAndStatusIn(any(), any())).willReturn(true);

        assertThatThrownBy(() -> documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID, new DocumentRevisionJobCreateCommand(List.of(DOCUMENT_ID))))
                .isInstanceOf(DocumentRevisionAlreadyInProgressException.class);

        verifyNoInteractions(documentRepository, documentRevisionProcessor);
        verify(suggestionRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("다른 프로젝트 문서를 요청하면 DocumentNotFoundException")
    void 잡_생성_다른_프로젝트_문서() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(suggestionRepository.existsByMeetingIdAndStatusIn(any(), any())).willReturn(false);
        Document otherProjectDocument = Document.builder()
                .projectId(999L)
                .category(DocumentCategory.SPECIFICATION)
                .title("제목")
                .content("본문")
                .authorId(REQUESTER_ID)
                .build();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(otherProjectDocument));

        assertThatThrownBy(() -> documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID, new DocumentRevisionJobCreateCommand(List.of(DOCUMENT_ID))))
                .isInstanceOf(DocumentNotFoundException.class);

        verify(suggestionRepository, never()).saveAll(any());
    }

    @Test
    @DisplayName("MEETING_NOTE 카테고리 문서를 요청하면 DocumentNotFoundException")
    void 잡_생성_회의록_카테고리_문서() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(suggestionRepository.existsByMeetingIdAndStatusIn(any(), any())).willReturn(false);
        Document meetingNote = Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.MEETING_NOTE)
                .title("회의록")
                .content("본문")
                .authorId(REQUESTER_ID)
                .build();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(meetingNote));

        assertThatThrownBy(() -> documentRevisionJobService.createJob(
                PROJECT_ID, MEETING_ID, REQUESTER_ID, new DocumentRevisionJobCreateCommand(List.of(DOCUMENT_ID))))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    private Document document(UUID id, String content) {
        return Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.SPECIFICATION)
                .title("제목")
                .content(content)
                .authorId(REQUESTER_ID)
                .build();
    }

    private MeetingMinutesResult minutes() {
        return new MeetingMinutesResult(100L, MEETING_ID, "회의록 제목", "회의록 내용", REQUESTER_ID, Instant.now());
    }
}
