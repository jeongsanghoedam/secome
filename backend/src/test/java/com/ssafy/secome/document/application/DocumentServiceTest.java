package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long AUTHOR_ID = 10L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private DocumentService documentService;

    @Test
    @DisplayName("작성자가 수정하면 카테고리·제목·내용이 모두 바뀐다")
    void 문서_수정_성공() {
        Document document = document();
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(documentRepository.findByIdAndProjectId(DOCUMENT_ID, PROJECT_ID)).willReturn(Optional.of(document));

        DocumentResult updated = documentService.updateDocument(
                PROJECT_ID,
                DOCUMENT_ID,
                AUTHOR_ID,
                new DocumentUpdateCommand(DocumentCategory.RETROSPECTIVE, "7월 회고", "회고 내용")
        );

        assertThat(updated.category()).isEqualTo(DocumentCategory.RETROSPECTIVE);
        assertThat(updated.title()).isEqualTo("7월 회고");
        assertThat(updated.content()).isEqualTo("회고 내용");
        assertThat(updated.authorId()).isEqualTo(AUTHOR_ID);
        assertThat(document.getTitle()).isEqualTo("7월 회고");
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트면 NotFoundException")
    void 문서_수정_프로젝트_없음() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> documentService.updateDocument(
                PROJECT_ID,
                DOCUMENT_ID,
                AUTHOR_ID,
                request()
        )).isInstanceOf(NotFoundException.class);
    }

    @Test
    @DisplayName("해당 프로젝트에 문서가 없으면 DocumentNotFoundException")
    void 문서_수정_문서_없음() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(documentRepository.findByIdAndProjectId(DOCUMENT_ID, PROJECT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.updateDocument(
                PROJECT_ID,
                DOCUMENT_ID,
                AUTHOR_ID,
                request()
        )).isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("작성자가 아니면 NotDocumentAuthorException 이고 문서는 그대로다")
    void 문서_수정_작성자_아님() {
        Document document = document();
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(true);
        given(documentRepository.findByIdAndProjectId(DOCUMENT_ID, PROJECT_ID)).willReturn(Optional.of(document));

        assertThatThrownBy(() -> documentService.updateDocument(
                PROJECT_ID,
                DOCUMENT_ID,
                99L,
                request()
        )).isInstanceOf(NotDocumentAuthorException.class);

        assertThat(document.getTitle()).isEqualTo("기존 제목");
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 문서를 조회하기도 전에 NotProjectMemberException")
    void 문서_수정_멤버_아님() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(false);

        assertThatThrownBy(() -> documentService.updateDocument(
                PROJECT_ID,
                DOCUMENT_ID,
                AUTHOR_ID,
                request()
        )).isInstanceOf(NotProjectMemberException.class);

        verify(documentRepository, never()).findByIdAndProjectId(any(), any());
    }

    @Test
    @DisplayName("멤버가 아니면 목록도 조회할 수 없다")
    void 문서_목록_멤버_아님() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(false);

        assertThatThrownBy(() -> documentService.getDocuments(PROJECT_ID, AUTHOR_ID, null))
                .isInstanceOf(NotProjectMemberException.class);

        verify(documentRepository, never())
                .findByProjectIdAndCategoryOrderByCreatedAtDesc(any(), any());
    }

    @Test
    @DisplayName("멤버가 아니면 문서를 생성할 수 없다")
    void 문서_생성_멤버_아님() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(false);

        assertThatThrownBy(() -> documentService.createDocument(
                PROJECT_ID,
                AUTHOR_ID,
                new DocumentCreateCommand(DocumentCategory.RETROSPECTIVE, "7월 회고", "회고 내용", null, null)
        )).isInstanceOf(NotProjectMemberException.class);

        verify(documentRepository, never()).save(any());
    }

    @Test
    @DisplayName("자식 문서는 부모 아래로 중첩되고, 부모가 없는 문서만 루트로 올라온다")
    void 문서_트리_조회() {
        UUID rootId = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
        UUID childId = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000000");
        UUID otherRootId = UUID.fromString("cccccccc-0000-0000-0000-000000000000");
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(documentRepository.findByProjectIdOrderByCreatedAtAsc(PROJECT_ID)).willReturn(List.of(
                document(rootId, "요구사항 명세서", null),
                document(childId, "회원 기능 명세", rootId),
                document(otherRootId, "API 명세서", null)
        ));

        List<DocumentTreeResult> tree = documentService.getDocumentTree(PROJECT_ID, AUTHOR_ID);

        assertThat(tree).extracting(DocumentTreeResult::id).containsExactly(rootId, otherRootId);
        assertThat(tree.get(0).children()).extracting(DocumentTreeResult::id).containsExactly(childId);
        assertThat(tree.get(0).children().get(0).children()).isEmpty();
        assertThat(tree.get(1).children()).isEmpty();
    }

    @Test
    @DisplayName("부모가 이 프로젝트에 없는 문서는 루트로 올려서 트리에서 빠지지 않게 한다")
    void 문서_트리_부모_없는_자식() {
        UUID orphanId = UUID.fromString("dddddddd-0000-0000-0000-000000000000");
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(documentRepository.findByProjectIdOrderByCreatedAtAsc(PROJECT_ID)).willReturn(List.of(
                document(orphanId, "부모가 사라진 문서", DOCUMENT_ID)
        ));

        List<DocumentTreeResult> tree = documentService.getDocumentTree(PROJECT_ID, AUTHOR_ID);

        assertThat(tree).extracting(DocumentTreeResult::id).containsExactly(orphanId);
        assertThat(tree.get(0).parentId()).isEqualTo(DOCUMENT_ID);
    }

    private Document document(UUID id, String title, UUID parentId) {
        Document document = Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.PLANNING)
                .title(title)
                .content("내용")
                .authorId(AUTHOR_ID)
                .parentId(parentId)
                .build();
        ReflectionTestUtils.setField(document, "id", id);
        return document;
    }

    private Document document() {
        return Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.MEETING_NOTE)
                .title("기존 제목")
                .content("기존 내용")
                .authorId(AUTHOR_ID)
                .build();
    }

    private DocumentUpdateCommand request() {
        return new DocumentUpdateCommand(DocumentCategory.RETROSPECTIVE, "7월 회고", "회고 내용");
    }
}
