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
import com.ssafy.secome.folder.application.FolderNotFoundException;
import com.ssafy.secome.folder.application.FolderReader;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long AUTHOR_ID = 10L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private FolderReader folderReader;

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
    @DisplayName("문서 상세 조회는 프로젝트 ID 없이 문서 ID만으로 가능하다")
    void 문서_상세_조회_성공() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);

        DocumentResult result = documentService.getDocument(DOCUMENT_ID, AUTHOR_ID);

        assertThat(result.title()).isEqualTo("기존 제목");
        assertThat(result.content()).isEqualTo("기존 내용");
    }

    @Test
    @DisplayName("문서가 없으면 상세 조회도 DocumentNotFoundException")
    void 문서_상세_조회_문서_없음() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.getDocument(DOCUMENT_ID, AUTHOR_ID))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("문서가 속한 프로젝트의 멤버가 아니면 상세 조회도 NotProjectMemberException")
    void 문서_상세_조회_멤버_아님() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document()));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> documentService.getDocument(DOCUMENT_ID, 99L))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("다른 프로젝트의 폴더를 지정해 문서를 만들면 FolderNotFoundException")
    void 문서_생성_다른_프로젝트_폴더() {
        UUID otherProjectFolderId = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(folderReader.existsInProject(otherProjectFolderId, PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> documentService.createDocument(
                PROJECT_ID,
                AUTHOR_ID,
                new DocumentCreateCommand(DocumentCategory.PLANNING, "제목", "내용", null, otherProjectFolderId)
        )).isInstanceOf(FolderNotFoundException.class);

        verify(documentRepository, never()).save(any());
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
