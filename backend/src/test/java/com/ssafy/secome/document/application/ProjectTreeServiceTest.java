package com.ssafy.secome.document.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.document.domain.DocumentRepository;
import com.ssafy.secome.document.domain.DocumentTreeNode;
import com.ssafy.secome.folder.application.FolderNode;
import com.ssafy.secome.folder.application.FolderReader;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectTreeServiceTest {

    private static final Long PROJECT_ID = 1L;
    private static final Long MEMBER_ID = 10L;

    private static final UUID PLANNING = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
    private static final UUID MVP = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000000");
    private static final UUID SPEC_DOC = UUID.fromString("cccccccc-0000-0000-0000-000000000000");
    private static final UUID ROOT_DOC = UUID.fromString("dddddddd-0000-0000-0000-000000000000");

    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private FolderReader folderReader;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private ProjectTreeService projectTreeService;

    private void givenAccess() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, MEMBER_ID)).willReturn(true);
    }

    @Test
    @DisplayName("폴더 안에 하위 폴더와 문서가 함께 중첩되고, 폴더 없는 문서는 최상위로 나온다")
    void 트리_조립() {
        givenAccess();
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of(
                new FolderNode(PLANNING, null, "기획"),
                new FolderNode(MVP, PLANNING, "MVP")
        ));
        given(documentRepository.findTreeNodesByProjectId(PROJECT_ID)).willReturn(List.of(
                new DocumentTreeNode(SPEC_DOC, "요구사항 명세서", MVP),
                new DocumentTreeNode(ROOT_DOC, "회의록", null)
        ));

        List<ProjectTreeResult> tree = projectTreeService.getProjectTree(PROJECT_ID, MEMBER_ID);

        // 최상위: 폴더(기획)가 먼저, 폴더 없는 문서(회의록)가 나중
        assertThat(tree)
                .extracting(ProjectTreeResult::type, ProjectTreeResult::title)
                .containsExactly(tuple("FOLDER", "기획"), tuple("DOCUMENT", "회의록"));

        List<ProjectTreeResult> planningChildren = tree.get(0).children();
        assertThat(planningChildren)
                .extracting(ProjectTreeResult::type, ProjectTreeResult::title)
                .containsExactly(tuple("FOLDER", "MVP"));

        assertThat(planningChildren.get(0).children())
                .extracting(ProjectTreeResult::type, ProjectTreeResult::title, ProjectTreeResult::parentId)
                .containsExactly(tuple("DOCUMENT", "요구사항 명세서", MVP));
    }

    @Test
    @DisplayName("같은 폴더 안에서는 하위 폴더가 문서보다 먼저 나온다")
    void 같은_깊이에서_폴더_우선() {
        givenAccess();
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of(
                new FolderNode(PLANNING, null, "기획"),
                new FolderNode(MVP, PLANNING, "MVP")
        ));
        given(documentRepository.findTreeNodesByProjectId(PROJECT_ID)).willReturn(List.of(
                new DocumentTreeNode(SPEC_DOC, "기획 안에 있는 문서", PLANNING)
        ));

        List<ProjectTreeResult> tree = projectTreeService.getProjectTree(PROJECT_ID, MEMBER_ID);

        assertThat(tree.get(0).children())
                .extracting(ProjectTreeResult::type)
                .containsExactly("FOLDER", "DOCUMENT");
    }

    @Test
    @DisplayName("문서는 자식을 갖지 않으므로 children 이 항상 비어 있다")
    void 문서는_자식_없음() {
        givenAccess();
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of());
        given(documentRepository.findTreeNodesByProjectId(PROJECT_ID)).willReturn(List.of(
                new DocumentTreeNode(ROOT_DOC, "회의록", null)
        ));

        List<ProjectTreeResult> tree = projectTreeService.getProjectTree(PROJECT_ID, MEMBER_ID);

        assertThat(tree).hasSize(1);
        assertThat(tree.get(0).children()).isEmpty();
    }

    @Test
    @DisplayName("소속 폴더가 목록에 없는 문서는 최상위로 올려 트리에서 빠지지 않게 한다")
    void 폴더_없는_문서는_루트로() {
        UUID missingFolder = UUID.fromString("eeeeeeee-0000-0000-0000-000000000000");
        givenAccess();
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of());
        given(documentRepository.findTreeNodesByProjectId(PROJECT_ID)).willReturn(List.of(
                new DocumentTreeNode(SPEC_DOC, "폴더가 사라진 문서", missingFolder)
        ));

        List<ProjectTreeResult> tree = projectTreeService.getProjectTree(PROJECT_ID, MEMBER_ID);

        assertThat(tree).extracting(ProjectTreeResult::id).containsExactly(SPEC_DOC);
        assertThat(tree.get(0).parentId()).isEqualTo(missingFolder);
    }

    @Test
    @DisplayName("아무것도 없으면 빈 트리를 반환한다")
    void 빈_트리() {
        givenAccess();
        given(folderReader.nodesOf(PROJECT_ID)).willReturn(List.of());
        given(documentRepository.findTreeNodesByProjectId(PROJECT_ID)).willReturn(List.of());

        assertThat(projectTreeService.getProjectTree(PROJECT_ID, MEMBER_ID)).isEmpty();
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트면 조회하기도 전에 ProjectNotFoundException")
    void 프로젝트_없음() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> projectTreeService.getProjectTree(PROJECT_ID, MEMBER_ID))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(folderReader, never()).nodesOf(any());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 NotProjectMemberException")
    void 멤버_아님() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMembershipReader.isMember(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> projectTreeService.getProjectTree(PROJECT_ID, 99L))
                .isInstanceOf(NotProjectMemberException.class);

        verify(folderReader, never()).nodesOf(any());
    }
}
