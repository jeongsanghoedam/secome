package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.secome.document.domain.DocumentRevisionSuggestion;
import com.ssafy.secome.document.domain.DocumentRevisionSuggestionRepository;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentRevisionRejectServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final UUID JOB_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Long REQUESTER_ID = 10L;
    private static final Long SUGGESTION_ID = 100L;

    @Mock
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private DocumentRevisionRejectService documentRevisionRejectService;

    @Test
    @DisplayName("완료된 제안을 거절하면 REJECTED가 된다")
    void 거절_성공() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion suggestion = completedSuggestion();
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(suggestion));

        documentRevisionRejectService.reject(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID);

        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.REJECTED);
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 제안 조회도 안 하고 막힌다")
    void 거절_멤버_아님() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentRevisionRejectService.reject(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(NotProjectMemberException.class);

        verifyNoInteractions(suggestionRepository);
    }

    @Test
    @DisplayName("제안이 없으면 REVISION_004")
    void 거절_제안_없음() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentRevisionRejectService.reject(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentRevisionSuggestionNotFoundException.class);
    }

    @Test
    @DisplayName("다른 프로젝트의 제안이면 REVISION_004 — 못 찾은 것처럼 처리")
    void 거절_다른_프로젝트_제안() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion otherProjectSuggestion = DocumentRevisionSuggestion.create(
                JOB_ID, 999L, MEETING_ID, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
        otherProjectSuggestion.complete("고친 전문");
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(otherProjectSuggestion));

        assertThatThrownBy(() -> documentRevisionRejectService.reject(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentRevisionSuggestionNotFoundException.class);
    }

    @Test
    @DisplayName("COMPLETED가 아니면 REVISION_002")
    void 거절_완료_아님() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion pending = DocumentRevisionSuggestion.create(
                JOB_ID, PROJECT_ID, MEETING_ID, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(pending));

        assertThatThrownBy(() -> documentRevisionRejectService.reject(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentRevisionNotCompletedException.class);

        assertThat(pending.getStatus()).isEqualTo(RevisionStatus.PENDING);
    }

    private DocumentRevisionSuggestion completedSuggestion() {
        DocumentRevisionSuggestion suggestion = DocumentRevisionSuggestion.create(
                JOB_ID, PROJECT_ID, MEETING_ID, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
        suggestion.complete("고친 전문");
        return suggestion;
    }
}
