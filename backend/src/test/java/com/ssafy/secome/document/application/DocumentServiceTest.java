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
import com.ssafy.secome.folder.application.FolderPathSegment;
import com.ssafy.secome.folder.application.FolderReader;
import com.ssafy.secome.meeting.application.MeetingReferenceReader;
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

@ExtendWith(MockitoExtension.class)
class DocumentServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long AUTHOR_ID = 10L;
    private static final Long LEADER_ID = 20L;
    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID FOLDER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private FolderReader folderReader;

    @Mock
    private MeetingReferenceReader meetingReferenceReader;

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
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);

        DocumentResult updated = documentService.updateDocument(
                DOCUMENT_ID,
                AUTHOR_ID,
                new DocumentUpdateCommand(DocumentCategory.RETROSPECTIVE, "7월 회고", "회고 내용")
        );

        assertThat(updated.category()).isEqualTo(DocumentCategory.RETROSPECTIVE);
        assertThat(updated.title()).isEqualTo("7월 회고");
        assertThat(updated.content()).isEqualTo("회고 내용");
        assertThat(document.getTitle()).isEqualTo("7월 회고");
    }

    @Test
    @DisplayName("문서가 없으면 DocumentNotFoundException — 멤버 검증보다 먼저 걸린다")
    void 문서_수정_문서_없음() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.updateDocument(DOCUMENT_ID, AUTHOR_ID, request()))
                .isInstanceOf(DocumentNotFoundException.class);

        verify(projectMembershipReader, never()).isMember(any(), any());
    }

    @Test
    @DisplayName("작성자가 아니어도 프로젝트 멤버면 수정할 수 있다 — 팀 문서는 함께 다듬는다")
    void 문서_수정_작성자_아닌_멤버() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(true);

        DocumentResult updated = documentService.updateDocument(DOCUMENT_ID, 99L, request());

        assertThat(updated.title()).isEqualTo("7월 회고");
        assertThat(document.getTitle()).isEqualTo("7월 회고");
        assertThat(updated.authorId()).isEqualTo(AUTHOR_ID);
    }

    @Test
    @DisplayName("문서가 속한 프로젝트의 멤버가 아니면 수정할 수 없다")
    void 문서_수정_멤버_아님() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> documentService.updateDocument(DOCUMENT_ID, 99L, request()))
                .isInstanceOf(NotProjectMemberException.class);

        assertThat(document.getTitle()).isEqualTo("기존 제목");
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
                new DocumentCreateCommand(DocumentCategory.RETROSPECTIVE, "7월 회고", "회고 내용", null)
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
                new DocumentCreateCommand(DocumentCategory.PLANNING, "제목", "내용", otherProjectFolderId)
        )).isInstanceOf(FolderNotFoundException.class);

        verify(documentRepository, never()).save(any());
    }

    @Test
    @DisplayName("작성자 본인은 자기 문서를 삭제할 수 있다")
    void 문서_삭제_작성자() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);

        documentService.deleteDocument(DOCUMENT_ID, AUTHOR_ID);

        verify(documentRepository).delete(document);
    }

    @Test
    @DisplayName("작성자가 아니어도 프로젝트 리더면 삭제할 수 있다")
    void 문서_삭제_리더() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, LEADER_ID)).willReturn(true);
        given(projectMembershipReader.isLeader(PROJECT_ID, LEADER_ID)).willReturn(true);

        documentService.deleteDocument(DOCUMENT_ID, LEADER_ID);

        verify(documentRepository).delete(document);
    }

    @Test
    @DisplayName("회의 참고 문서로 등록되어 있으면 삭제를 막는다 — FK 위반이 500 으로 새는 것을 방지")
    void 문서_삭제_회의_참조중() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document()));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(meetingReferenceReader.isReferencedByMeeting(DOCUMENT_ID)).willReturn(true);

        assertThatThrownBy(() -> documentService.deleteDocument(DOCUMENT_ID, AUTHOR_ID))
                .isInstanceOf(DocumentReferencedByMeetingException.class);

        verify(documentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("작성자도 리더도 아닌 멤버는 삭제할 수 없다")
    void 문서_삭제_권한_없음() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document()));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(true);
        given(projectMembershipReader.isLeader(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> documentService.deleteDocument(DOCUMENT_ID, 99L))
                .isInstanceOf(NotDocumentAuthorException.class);

        verify(documentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("문서가 없으면 DocumentNotFoundException")
    void 문서_삭제_문서_없음() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.deleteDocument(DOCUMENT_ID, AUTHOR_ID))
                .isInstanceOf(DocumentNotFoundException.class);

        verify(documentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("문서가 속한 프로젝트의 멤버가 아니면 권한을 따지기도 전에 막힌다")
    void 문서_삭제_멤버_아님() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document()));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> documentService.deleteDocument(DOCUMENT_ID, 99L))
                .isInstanceOf(NotProjectMemberException.class);

        verify(projectMembershipReader, never()).isLeader(any(), any());
        verify(documentRepository, never()).delete(any());
    }

    @Test
    @DisplayName("다른 폴더로 옮기면 folderId 가 바뀐다")
    void 문서_이동_성공() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(folderReader.existsInProject(FOLDER_ID, PROJECT_ID)).willReturn(true);

        DocumentResult moved = documentService.moveDocument(
                DOCUMENT_ID, AUTHOR_ID, new DocumentMoveCommand(FOLDER_ID));

        assertThat(moved.folderId()).isEqualTo(FOLDER_ID);
        assertThat(document.getFolderId()).isEqualTo(FOLDER_ID);
    }

    @Test
    @DisplayName("folderId 를 null 로 보내면 폴더 밖 최상위로 올라간다 — 폴더 검증도 건너뛴다")
    void 문서_이동_최상위로() {
        Document document = document();
        document.moveTo(FOLDER_ID);
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);

        DocumentResult moved = documentService.moveDocument(
                DOCUMENT_ID, AUTHOR_ID, new DocumentMoveCommand(null));

        assertThat(moved.folderId()).isNull();
        verify(folderReader, never()).existsInProject(any(), any());
    }

    @Test
    @DisplayName("작성자가 아니어도 프로젝트 멤버면 옮길 수 있다 — 위치는 내용이 아니다")
    void 문서_이동_작성자_아닌_멤버() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, LEADER_ID)).willReturn(true);
        given(folderReader.existsInProject(FOLDER_ID, PROJECT_ID)).willReturn(true);

        DocumentResult moved = documentService.moveDocument(
                DOCUMENT_ID, LEADER_ID, new DocumentMoveCommand(FOLDER_ID));

        assertThat(moved.folderId()).isEqualTo(FOLDER_ID);
    }

    @Test
    @DisplayName("다른 프로젝트의 폴더로는 옮길 수 없다")
    void 문서_이동_다른_프로젝트_폴더() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(folderReader.existsInProject(FOLDER_ID, PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> documentService.moveDocument(
                DOCUMENT_ID, AUTHOR_ID, new DocumentMoveCommand(FOLDER_ID)))
                .isInstanceOf(FolderNotFoundException.class);

        assertThat(document.getFolderId()).isNull();
    }

    @Test
    @DisplayName("없는 문서는 옮길 수 없다")
    void 문서_이동_문서_없음() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.moveDocument(
                DOCUMENT_ID, AUTHOR_ID, new DocumentMoveCommand(FOLDER_ID)))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("문서가 속한 프로젝트의 멤버가 아니면 옮길 수 없다")
    void 문서_이동_멤버_아님() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document()));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> documentService.moveDocument(
                DOCUMENT_ID, 99L, new DocumentMoveCommand(FOLDER_ID)))
                .isInstanceOf(NotProjectMemberException.class);

        verify(folderReader, never()).existsInProject(any(), any());
    }

    @Test
    @DisplayName("상세 조회는 문서가 담긴 폴더의 경로를 함께 돌려준다")
    void 문서_상세_조회_폴더_경로_포함() {
        Document document = Document.builder()
                .projectId(PROJECT_ID)
                .category(DocumentCategory.MEETING_NOTE)
                .title("기존 제목")
                .content("기존 내용")
                .authorId(AUTHOR_ID)
                .folderId(FOLDER_ID)
                .build();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);
        given(folderReader.pathOf(FOLDER_ID, PROJECT_ID))
                .willReturn(List.of(new FolderPathSegment(FOLDER_ID, "기획")));

        DocumentDetailResult result = documentService.getDocumentDetail(DOCUMENT_ID, AUTHOR_ID);

        assertThat(result.document().title()).isEqualTo("기존 제목");
        assertThat(result.folderPath()).extracting(FolderPathSegment::name).containsExactly("기획");
    }

    @Test
    @DisplayName("이름 변경은 제목만 바꾸고 본문·카테고리·위치는 그대로 둔다")
    void 문서_이름_변경_성공() {
        Document document = document();
        document.moveTo(FOLDER_ID);
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, AUTHOR_ID)).willReturn(true);

        DocumentResult renamed = documentService.renameDocument(
                DOCUMENT_ID, AUTHOR_ID, new DocumentRenameCommand("새 제목"));

        assertThat(renamed.title()).isEqualTo("새 제목");
        assertThat(renamed.content()).isEqualTo("기존 내용");
        assertThat(renamed.category()).isEqualTo(DocumentCategory.MEETING_NOTE);
        assertThat(renamed.folderId()).isEqualTo(FOLDER_ID);
    }

    @Test
    @DisplayName("작성자가 아니어도 프로젝트 멤버면 이름을 바꿀 수 있다")
    void 문서_이름_변경_작성자_아닌_멤버() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(true);

        DocumentResult renamed = documentService.renameDocument(
                DOCUMENT_ID, 99L, new DocumentRenameCommand("새 제목"));

        assertThat(renamed.title()).isEqualTo("새 제목");
    }

    @Test
    @DisplayName("없는 문서는 이름을 바꿀 수 없다")
    void 문서_이름_변경_문서_없음() {
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> documentService.renameDocument(
                DOCUMENT_ID, AUTHOR_ID, new DocumentRenameCommand("새 제목")))
                .isInstanceOf(DocumentNotFoundException.class);
    }

    @Test
    @DisplayName("문서가 속한 프로젝트의 멤버가 아니면 이름을 바꿀 수 없다")
    void 문서_이름_변경_멤버_아님() {
        Document document = document();
        given(documentRepository.findById(DOCUMENT_ID)).willReturn(Optional.of(document));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> documentService.renameDocument(
                DOCUMENT_ID, 99L, new DocumentRenameCommand("새 제목")))
                .isInstanceOf(NotProjectMemberException.class);

        assertThat(document.getTitle()).isEqualTo("기존 제목");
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
