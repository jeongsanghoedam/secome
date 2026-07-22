package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import java.util.List;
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
        given(projectRepository.findAllById(Set.of(1L, 2L))).willReturn(List.of(
                project(1L, "정상회담 MVP"),
                project(2L, "사이드 프로젝트")
        ));

        List<MyProjectResult> result = projectQueryService.findMyProjects(10L);

        assertThat(result)
                .extracting(MyProjectResult::projectId, MyProjectResult::projectName, MyProjectResult::role)
                .containsExactlyInAnyOrder(
                        tuple(1L, "정상회담 MVP", ProjectRole.LEADER),
                        tuple(2L, "사이드 프로젝트", ProjectRole.MEMBER)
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
}
