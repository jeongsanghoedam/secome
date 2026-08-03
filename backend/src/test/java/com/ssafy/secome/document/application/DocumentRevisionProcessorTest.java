package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.ai.application.DocumentRevisionAiService;
import com.ssafy.secome.ai.infrastructure.AiServerCommunicationException;
import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.minutes.application.MeetingMinutesResult;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// @Async는 스레드풀 없이 이 클래스를 그대로 동기 호출해 검증한다 — 실제로 스레드풀을
// 태우는 건 테스트를 느리고 불안정하게 만든다(비동기 여부는 설정의 책임, 로직은 메서드의 책임).
@ExtendWith(MockitoExtension.class)
class DocumentRevisionProcessorTest {

    private static final Long SUGGESTION_ID = 1L;
    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final Long REQUESTER_ID = 10L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Mock
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private MeetingMinutesService meetingMinutesService;

    @Mock
    private DocumentRevisionAiService documentRevisionAiService;

    @InjectMocks
    private DocumentRevisionProcessor documentRevisionProcessor;

    @Test
    @DisplayName("AI 호출이 성공하면 PROCESSING을 거쳐 COMPLETED로 저장된다")
    void 처리_성공() {
        DocumentRevisionSuggestion suggestion = suggestion();
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(suggestion));
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document()));
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(documentRevisionAiService.reviseDocument("제목", "원문", "회의록 내용")).willReturn("고친 전문");

        documentRevisionProcessor.process(SUGGESTION_ID);

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.COMPLETED);
        assertThat(suggestion.getSuggestedContent()).isEqualTo("고친 전문");
        verify(suggestionRepository, times(2)).save(suggestion);
    }

    @Test
    @DisplayName("AI 호출이 실패하면 FAILED + 사유로 저장된다")
    void 처리_AI_실패() {
        DocumentRevisionSuggestion suggestion = suggestion();
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(suggestion));
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document()));
        given(meetingMinutesService.getMinutes(MEETING_ID, REQUESTER_ID)).willReturn(minutes());
        given(documentRevisionAiService.reviseDocument(any(), any(), any()))
                .willThrow(new AiServerCommunicationException(new RuntimeException("연결 실패")));

        documentRevisionProcessor.process(SUGGESTION_ID);

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.FAILED);
        assertThat(suggestion.getFailureReason()).isNotBlank();
        verify(suggestionRepository, times(2)).save(suggestion);
    }

    @Test
    @DisplayName("문서가 그새 삭제됐으면 FAILED로 저장된다 — 예외가 새지 않는다")
    void 처리_문서_없음() {
        DocumentRevisionSuggestion suggestion = suggestion();
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(suggestion));
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.empty());

        documentRevisionProcessor.process(SUGGESTION_ID);

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.FAILED);
        verify(suggestionRepository, times(2)).save(suggestion);
    }

    @Test
    @DisplayName("suggestion 자체가 없으면(있을 수 없는 상태) 저장 없이 예외를 던진다")
    void 처리_제안_없음() {
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentRevisionProcessor.process(SUGGESTION_ID))
                .isInstanceOf(IllegalStateException.class);

        verify(suggestionRepository, never()).save(any());
    }

    private DocumentRevisionSuggestion suggestion() {
        return DocumentRevisionSuggestion.create(PROJECT_ID, MEETING_ID, DOCUMENT_ID, "원문", REQUESTER_ID);
    }

    private Document document() {
        return Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.SPECIFICATION)
                .title("제목")
                .content("원문")
                .authorId(REQUESTER_ID)
                .build();
    }

    private MeetingMinutesResult minutes() {
        return new MeetingMinutesResult(100L, MEETING_ID, "회의록 제목", "회의록 내용", REQUESTER_ID, Instant.now());
    }
}
