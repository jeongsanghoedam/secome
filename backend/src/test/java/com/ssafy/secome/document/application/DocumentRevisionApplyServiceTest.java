package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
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
class DocumentRevisionApplyServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEETING_ID = 2L;
    private static final UUID JOB_ID = UUID.fromString("99999999-9999-9999-9999-999999999999");
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final Long REQUESTER_ID = 10L;
    private static final Long SUGGESTION_ID = 100L;

    @Mock
    private DocumentRevisionSuggestionRepository suggestionRepository;

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private DocumentRevisionApplyService documentRevisionApplyService;

    @Test
    @DisplayName("완료된 제안을 승인하면 문서 본문이 바뀌고 제안은 APPLIED가 된다")
    void 적용_성공() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion suggestion = completedSuggestion();
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(suggestion));
        Document document = document("원문");
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));

        documentRevisionApplyService.apply(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID);

        assertThat(document.getContent()).isEqualTo("고친 전문");
        assertThat(suggestion.getStatus()).isEqualTo(RevisionStatus.APPLIED);
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 제안 조회도 안 하고 막힌다")
    void 적용_멤버_아님() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(false);

        assertThatThrownBy(() -> documentRevisionApplyService.apply(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(NotProjectMemberException.class);

        verifyNoInteractions(suggestionRepository, documentRepository);
    }

    @Test
    @DisplayName("제안이 없으면 REVISION_004")
    void 적용_제안_없음() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentRevisionApplyService.apply(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentRevisionSuggestionNotFoundException.class);
    }

    @Test
    @DisplayName("다른 프로젝트의 제안이면 REVISION_004 — 못 찾은 것처럼 처리")
    void 적용_다른_프로젝트_제안() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion otherProjectSuggestion = DocumentRevisionSuggestion.create(
                JOB_ID, 999L, MEETING_ID, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
        otherProjectSuggestion.complete("고친 전문");
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(otherProjectSuggestion));

        assertThatThrownBy(() -> documentRevisionApplyService.apply(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentRevisionSuggestionNotFoundException.class);

        verifyNoInteractions(documentRepository);
    }

    @Test
    @DisplayName("COMPLETED가 아니면 REVISION_002")
    void 적용_완료_아님() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        DocumentRevisionSuggestion pending = DocumentRevisionSuggestion.create(
                JOB_ID, PROJECT_ID, MEETING_ID, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(pending));

        assertThatThrownBy(() -> documentRevisionApplyService.apply(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentRevisionNotCompletedException.class);

        verifyNoInteractions(documentRepository);
    }

    @Test
    @DisplayName("문서가 그 사이 삭제됐으면 DOC_001")
    void 적용_문서_없음() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(completedSuggestion()));
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentRevisionApplyService.apply(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("검토하는 사이 문서가 편집됐으면 REVISION_003 — 문서는 그대로 둔다")
    void 적용_충돌() {
        given(projectMembershipReader.isMember(PROJECT_ID, REQUESTER_ID)).willReturn(true);
        given(suggestionRepository.findById(SUGGESTION_ID)).willReturn(Optional.of(completedSuggestion()));
        Document document = document("누군가 먼저 편집한 본문");
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));

        assertThatThrownBy(() -> documentRevisionApplyService.apply(PROJECT_ID, SUGGESTION_ID, REQUESTER_ID))
                .isInstanceOf(DocumentRevisionConflictException.class);

        assertThat(document.getContent()).isEqualTo("누군가 먼저 편집한 본문");
    }

    private DocumentRevisionSuggestion completedSuggestion() {
        DocumentRevisionSuggestion suggestion = DocumentRevisionSuggestion.create(
                JOB_ID, PROJECT_ID, MEETING_ID, DOCUMENT_ID, "제목", "원문", REQUESTER_ID);
        suggestion.complete("고친 전문");
        return suggestion;
    }

    private Document document(String content) {
        return Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.SPECIFICATION)
                .title("제목")
                .content(content)
                .authorId(REQUESTER_ID)
                .build();
    }
}
