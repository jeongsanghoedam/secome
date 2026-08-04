package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import com.ssafy.secome.support.storage.FileStorage;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectQueryServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private FileStorage fileStorage;

    @InjectMocks
    private ProjectQueryService projectQueryService;

    private Project project(Long id, String name) {
        Project project = Project.create(1L, name, "설명");
        ReflectionTestUtils.setField(project, "id", id);
        return project;
    }

    @Test
    @DisplayName("내가 속한 프로젝트들을 각각의 역할과 함께 반환한다")
    void 목록_조회() {
        ProjectMember member2 = ProjectMember.leader(2L, 10L);
        ReflectionTestUtils.setField(member2, "role", ProjectRole.MEMBER);

        given(projectMemberRepository.findByMemberId(10L)).willReturn(List.of(
                ProjectMember.leader(1L, 10L),
                member2
        ));
        Project withImage = project(1L, "정상회담 MVP");
        withImage.changeImage("projects/1/image/abc.png");
        given(projectRepository.findAllById(Set.of(1L, 2L))).willReturn(List.of(
                withImage,
                project(2L, "사이드 프로젝트")
        ));
        given(fileStorage.publicUrl("projects/1/image/abc.png"))
                .willReturn(URI.create("https://secome.io/upload/projects/1/image/abc.png"));

        List<MyProjectResult> result = projectQueryService.findMyProjects(10L);

        assertThat(result)
                .extracting(MyProjectResult::projectId, MyProjectResult::projectName,
                        MyProjectResult::role, MyProjectResult::imageUrl)
                .containsExactlyInAnyOrder(
                        tuple(1L, "정상회담 MVP", ProjectRole.LEADER,
                                "https://secome.io/upload/projects/1/image/abc.png"),
                        // 대표 이미지가 없는 프로젝트는 null — 목록에서도 폴백은 프론트가 정한다.
                        tuple(2L, "사이드 프로젝트", ProjectRole.MEMBER, null)
                );
    }

    @Test
    @DisplayName("속한 프로젝트가 없으면 빈 목록을 반환한다")
    void 소속_없음() {
        given(projectMemberRepository.findByMemberId(10L)).willReturn(List.of());
        given(projectRepository.findAllById(Set.of())).willReturn(List.of());

        List<MyProjectResult> result = projectQueryService.findMyProjects(10L);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("프로젝트 상세 정보를 인원수와 함께 반환한다")
    void 상세_조회() {
        Project project = project(1L, "정상회담 MVP");

        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        given(projectMemberRepository.countByProjectId(1L)).willReturn(4L);

        ProjectDetailResult result = projectQueryService.getProjectDetail(1L);

        assertThat(result.projectId()).isEqualTo(1L);
        assertThat(result.projectName()).isEqualTo("정상회담 MVP");
        assertThat(result.memberCount()).isEqualTo(4L);
        assertThat(result.createdBy()).isEqualTo(1L);
        // Project.create()는 createdAt을 안 채운다(@PrePersist가 실제 저장 시점에만 채움).
        // 어떤 값이든 그대로 전달되는지만 보면 되므로 null도 충분히 증명이 된다.
        assertThat(result.createdAt()).isNull();
    }

    @Test
    @DisplayName("대표 이미지가 없으면 imageUrl 이 null 이다 — 폴백은 프론트가 정한다")
    void 상세_조회_이미지_없음() {
        given(projectRepository.findById(1L)).willReturn(Optional.of(project(1L, "프로젝트")));
        given(projectMemberRepository.countByProjectId(1L)).willReturn(1L);

        assertThat(projectQueryService.getProjectDetail(1L).imageUrl()).isNull();
    }

    @Test
    @DisplayName("대표 이미지가 있으면 저장된 키로 만든 공개 주소를 준다")
    void 상세_조회_이미지_있음() {
        Project project = project(1L, "프로젝트");
        project.changeImage("projects/1/image/abc.png");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        given(projectMemberRepository.countByProjectId(1L)).willReturn(1L);
        given(fileStorage.publicUrl("projects/1/image/abc.png"))
                .willReturn(URI.create("https://secome.io/upload/projects/1/image/abc.png"));

        assertThat(projectQueryService.getProjectDetail(1L).imageUrl())
                .isEqualTo("https://secome.io/upload/projects/1/image/abc.png");
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트를 조회하면 ProjectNotFoundException")
    void 상세_조회_존재하지_않음() {
        given(projectRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> projectQueryService.getProjectDetail(999L))
                .isInstanceOf(ProjectNotFoundException.class);
    }
}
