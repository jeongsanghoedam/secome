package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.folder.application.FolderNode;
import com.ssafy.secome.folder.application.FolderNotFoundException;
import com.ssafy.secome.folder.application.FolderReader;
import com.ssafy.secome.folder.application.NotProjectMemberException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FolderDeletionServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 10L;
    private static final UUID ROOT = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
    private static final UUID CHILD = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000000");
    private static final UUID GRANDCHILD = UUID.fromString("cccccccc-0000-0000-0000-000000000000");
    private static final UUID SIBLING = UUID.fromString("dddddddd-0000-0000-0000-000000000000");

    @Mock
    private FolderReader folderReader;

    @Mock
    private DocumentRepository documentRepository;

    @InjectMocks
    private FolderDeletionService folderDeletionService;

    @Test
    @DisplayName("폴더를 지우면 자신과 모든 자손 폴더가 함께 표시된다 — 손자까지")
    void 자손까지_함께_삭제() {
        given(folderReader.projectIdOfDeletable(ROOT, MEMBER_ID)).willReturn(PROJECT_ID);
        // 기획(ROOT) > MVP(CHILD) > 상세(GRANDCHILD),  그리고 형제로 개발(SIBLING)
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of(
                new FolderNode(ROOT, null, "기획"),
                new FolderNode(CHILD, ROOT, "MVP"),
                new FolderNode(GRANDCHILD, CHILD, "상세"),
                new FolderNode(SIBLING, null, "개발")));

        folderDeletionService.deleteFolder(ROOT, MEMBER_ID);

        ArgumentCaptor<java.util.Collection<UUID>> ids = ArgumentCaptor.forClass(java.util.Collection.class);
        verify(folderReader).softDeleteAll(ids.capture(), any());
        org.assertj.core.api.Assertions.assertThat(ids.getValue())
                .containsExactlyInAnyOrder(ROOT, CHILD, GRANDCHILD);
    }

    @Test
    @DisplayName("같은 폴더 집합으로 그 안의 문서도 함께 표시된다 — CASCADE 를 코드가 대신한다")
    void 하위_문서도_함께_삭제() {
        given(folderReader.projectIdOfDeletable(ROOT, MEMBER_ID)).willReturn(PROJECT_ID);
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of(
                new FolderNode(ROOT, null, "기획"),
                new FolderNode(CHILD, ROOT, "MVP")));

        folderDeletionService.deleteFolder(ROOT, MEMBER_ID);

        verify(documentRepository).softDeleteAllByFolderIds(eq(Set.of(ROOT, CHILD)), any(LocalDateTime.class));
    }

    @Test
    @DisplayName("폴더와 문서에 같은 시각이 찍힌다 — 나중에 이 묶음만 복구하기 위한 키다")
    void 같은_시각으로_표시된다() {
        given(folderReader.projectIdOfDeletable(ROOT, MEMBER_ID)).willReturn(PROJECT_ID);
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of(new FolderNode(ROOT, null, "기획")));

        folderDeletionService.deleteFolder(ROOT, MEMBER_ID);

        ArgumentCaptor<LocalDateTime> folderAt = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> documentAt = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(folderReader).softDeleteAll(any(), folderAt.capture());
        verify(documentRepository).softDeleteAllByFolderIds(any(), documentAt.capture());
        org.assertj.core.api.Assertions.assertThat(folderAt.getValue()).isEqualTo(documentAt.getValue());
    }

    @Test
    @DisplayName("없는 폴더는 지울 수 없다 — 폴더 존재 판단은 folder 도메인이 쥔다")
    void 폴더_없음() {
        given(folderReader.projectIdOfDeletable(ROOT, MEMBER_ID))
                .willThrow(new FolderNotFoundException(ROOT));

        assertThatThrownBy(() -> folderDeletionService.deleteFolder(ROOT, MEMBER_ID))
                .isInstanceOf(FolderNotFoundException.class);

        verify(documentRepository, never()).softDeleteAllByFolderIds(any(), any());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 지울 수 없다")
    void 멤버_아님() {
        given(folderReader.projectIdOfDeletable(ROOT, 99L))
                .willThrow(new NotProjectMemberException(PROJECT_ID, 99L));

        assertThatThrownBy(() -> folderDeletionService.deleteFolder(ROOT, 99L))
                .isInstanceOf(NotProjectMemberException.class);

        verify(documentRepository, never()).softDeleteAllByFolderIds(any(), any());
    }
}
