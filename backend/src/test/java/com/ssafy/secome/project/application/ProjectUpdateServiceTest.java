package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectUpdateServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberService projectMemberService;

    @InjectMocks
    private ProjectUpdateService projectUpdateService;

    @Test
    @DisplayName("리더가 수정하면 이름/설명이 반영된다")
    void 프로젝트_수정_성공() {
        Project project = Project.create(10L, "기존 이름", "기존 설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));

        Project result = projectUpdateService.updateProject(
                new UpdateProjectCommand(1L, 10L, "새 이름", "새 설명"));

        verify(projectMemberService).requireLeader(1L, 10L);
        assertThat(result.getProjectName()).isEqualTo("새 이름");
        assertThat(result.getDescription()).isEqualTo("새 설명");
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트면 ProjectNotFoundException, 권한 확인은 하지 않는다")
    void 프로젝트_수정_존재하지_않음() {
        given(projectRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> projectUpdateService.updateProject(
                new UpdateProjectCommand(999L, 10L, "새 이름", "새 설명")))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(projectMemberService, never()).requireLeader(any(), any());
    }

    @Test
    @DisplayName("요청자가 리더가 아니면 NotProjectLeaderException, 필드는 바뀌지 않는다")
    void 프로젝트_수정_리더_아님() {
        Project project = Project.create(10L, "기존 이름", "기존 설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        willThrow(new NotProjectLeaderException(20L))
                .given(projectMemberService).requireLeader(1L, 20L);

        assertThatThrownBy(() -> projectUpdateService.updateProject(
                new UpdateProjectCommand(1L, 20L, "새 이름", "새 설명")))
                .isInstanceOf(NotProjectLeaderException.class);

        assertThat(project.getProjectName()).isEqualTo("기존 이름");
    }
}
