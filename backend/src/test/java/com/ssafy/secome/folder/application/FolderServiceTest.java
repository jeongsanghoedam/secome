package com.ssafy.secome.folder.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.folder.domain.Folder;
import com.ssafy.secome.folder.domain.FolderRepository;
import com.ssafy.secome.folder.domain.FolderTreeNode;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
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
class FolderServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 10L;
    private static final UUID FOLDER_ID = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
    private static final UUID PARENT_ID = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000000");

    @Mock
    private FolderRepository folderRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private FolderService folderService;

    @Test
    @DisplayName("parentId 없이 만들면 최상위 폴더가 된다")
    void 최상위_폴더_생성() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
        given(folderRepository.save(any())).willAnswer(call -> call.getArgument(0));

        FolderResult folder = folderService.createFolder(
                PROJECT_ID, MEMBER_ID, new FolderCreateCommand("기획", null));

        assertThat(folder.name()).isEqualTo("기획");
        assertThat(folder.parentId()).isNull();
        assertThat(folder.projectId()).isEqualTo(PROJECT_ID);
    }

    @Test
    @DisplayName("parentId 를 주면 그 폴더의 하위 폴더로 만들어진다")
    void 하위_폴더_생성() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
        given(folderRepository.existsByIdAndProjectId(PARENT_ID, PROJECT_ID)).willReturn(true);
        given(folderRepository.save(any())).willAnswer(call -> call.getArgument(0));

        FolderResult folder = folderService.createFolder(
                PROJECT_ID, MEMBER_ID, new FolderCreateCommand("MVP", PARENT_ID));

        assertThat(folder.parentId()).isEqualTo(PARENT_ID);
    }

    @Test
    @DisplayName("다른 프로젝트의 폴더를 부모로 지정하면 FolderNotFoundException")
    void 다른_프로젝트_부모() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
        given(folderRepository.existsByIdAndProjectId(PARENT_ID, PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> folderService.createFolder(
                PROJECT_ID, MEMBER_ID, new FolderCreateCommand("MVP", PARENT_ID)))
                .isInstanceOf(FolderNotFoundException.class);

        verify(folderRepository, never()).save(any());
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트면 ProjectNotFoundException")
    void 프로젝트_없음() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> folderService.createFolder(
                PROJECT_ID, MEMBER_ID, new FolderCreateCommand("기획", null)))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(folderRepository, never()).save(any());
    }

    @Test
    @DisplayName("멤버가 아니면 폴더를 만들 수 없다")
    void 생성_멤버_아님() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> folderService.createFolder(
                PROJECT_ID, 99L, new FolderCreateCommand("기획", null)))
                .isInstanceOf(NotProjectMemberException.class);

        verify(folderRepository, never()).save(any());
    }

    @Test
    @DisplayName("폴더를 삭제한다. 하위 폴더·문서는 DB 의 CASCADE 가 함께 지운다")
    void 폴더_삭제() {
        Folder folder = Folder.create(PROJECT_ID, null, "기획");
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.of(folder));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);

        folderService.deleteFolder(FOLDER_ID, MEMBER_ID);

        verify(folderRepository).delete(folder);
    }

    @Test
    @DisplayName("없는 폴더를 지우려 하면 FolderNotFoundException")
    void 삭제_폴더_없음() {
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> folderService.deleteFolder(FOLDER_ID, MEMBER_ID))
                .isInstanceOf(FolderNotFoundException.class);

        verify(folderRepository, never()).delete(any());
    }

    @Test
    @DisplayName("폴더가 속한 프로젝트의 멤버가 아니면 삭제할 수 없다")
    void 삭제_멤버_아님() {
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.of(Folder.create(PROJECT_ID, null, "기획")));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> folderService.deleteFolder(FOLDER_ID, 99L))
                .isInstanceOf(NotProjectMemberException.class);

        verify(folderRepository, never()).delete(any());
    }

    @Test
    @DisplayName("다른 폴더 아래로 옮기면 parentId 가 바뀐다")
    void 이동_성공() {
        Folder folder = Folder.create(PROJECT_ID, null, "기획");
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.of(folder));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
        given(folderRepository.existsByIdAndProjectId(PARENT_ID, PROJECT_ID)).willReturn(true);
        given(folderRepository.findTreeNodesByProjectId(PROJECT_ID))
                .willReturn(List.of(new FolderTreeNode(PARENT_ID, null, "개발")));

        FolderResult moved = folderService.moveFolder(FOLDER_ID, MEMBER_ID, new FolderMoveCommand(PARENT_ID));

        assertThat(moved.parentId()).isEqualTo(PARENT_ID);
        assertThat(folder.getParentId()).isEqualTo(PARENT_ID);
    }

    @Test
    @DisplayName("parentId 를 null 로 보내면 최상위로 올라간다 — 사이클 검사도 건너뛴다")
    void 이동_최상위로() {
        Folder folder = Folder.create(PROJECT_ID, PARENT_ID, "기획");
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.of(folder));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);

        FolderResult moved = folderService.moveFolder(FOLDER_ID, MEMBER_ID, new FolderMoveCommand(null));

        assertThat(moved.parentId()).isNull();
        verify(folderRepository, never()).findTreeNodesByProjectId(any());
    }

    @Test
    @DisplayName("자기 자신 아래로는 옮길 수 없다")
    void 이동_자기자신() {
        Folder folder = Folder.create(PROJECT_ID, null, "기획");
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.of(folder));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
        given(folderRepository.existsByIdAndProjectId(FOLDER_ID, PROJECT_ID)).willReturn(true);

        assertThatThrownBy(() -> folderService.moveFolder(FOLDER_ID, MEMBER_ID, new FolderMoveCommand(FOLDER_ID)))
                .isInstanceOf(FolderCycleException.class);

        assertThat(folder.getParentId()).isNull();
    }

    @Test
    @DisplayName("자기 하위 폴더 아래로는 옮길 수 없다 — 손자여도 막는다")
    void 이동_자기_하위() {
        UUID childId = UUID.fromString("cccccccc-0000-0000-0000-000000000000");
        UUID grandChildId = UUID.fromString("dddddddd-0000-0000-0000-000000000000");
        Folder folder = Folder.create(PROJECT_ID, null, "기획");
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.of(folder));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
        given(folderRepository.existsByIdAndProjectId(grandChildId, PROJECT_ID)).willReturn(true);
        // 기획 > MVP > 상세  구조에서 "기획"을 "상세" 아래로 옮기려는 상황
        given(folderRepository.findTreeNodesByProjectId(PROJECT_ID)).willReturn(List.of(
                new FolderTreeNode(FOLDER_ID, null, "기획"),
                new FolderTreeNode(childId, FOLDER_ID, "MVP"),
                new FolderTreeNode(grandChildId, childId, "상세")));

        assertThatThrownBy(() -> folderService.moveFolder(FOLDER_ID, MEMBER_ID, new FolderMoveCommand(grandChildId)))
                .isInstanceOf(FolderCycleException.class);

        assertThat(folder.getParentId()).isNull();
    }

    @Test
    @DisplayName("다른 프로젝트의 폴더 아래로는 옮길 수 없다")
    void 이동_다른_프로젝트_폴더() {
        given(folderRepository.findById(FOLDER_ID))
                .willReturn(Optional.of(Folder.create(PROJECT_ID, null, "기획")));
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
        given(folderRepository.existsByIdAndProjectId(PARENT_ID, PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> folderService.moveFolder(FOLDER_ID, MEMBER_ID, new FolderMoveCommand(PARENT_ID)))
                .isInstanceOf(FolderNotFoundException.class);
    }

    @Test
    @DisplayName("없는 폴더는 옮길 수 없다")
    void 이동_폴더_없음() {
        given(folderRepository.findById(FOLDER_ID)).willReturn(Optional.empty());

        assertThatThrownBy(() -> folderService.moveFolder(FOLDER_ID, MEMBER_ID, new FolderMoveCommand(PARENT_ID)))
                .isInstanceOf(FolderNotFoundException.class);
    }

    @Test
    @DisplayName("폴더가 속한 프로젝트의 멤버가 아니면 옮길 수 없다")
    void 이동_멤버_아님() {
        given(folderRepository.findById(FOLDER_ID))
                .willReturn(Optional.of(Folder.create(PROJECT_ID, null, "기획")));
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> folderService.moveFolder(FOLDER_ID, 99L, new FolderMoveCommand(PARENT_ID)))
                .isInstanceOf(NotProjectMemberException.class);
    }
}
