package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.project.domain.ProjectInterviewAnswerRepository;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectDeletionServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private ProjectInterviewAnswerRepository projectInterviewAnswerRepository;

    @Mock
    private ProjectMemberService projectMemberService;

    @InjectMocks
    private ProjectDeletionService projectDeletionService;

    @Test
    @DisplayName("리더가 삭제하면 멤버십, 인터뷰 답변, 프로젝트가 함께 삭제된다")
    void 프로젝트_삭제_성공() {
        given(projectRepository.existsById(1L)).willReturn(true);

        projectDeletionService.deleteProject(1L, 10L);

        verify(projectMemberService).requireLeader(1L, 10L);
        verify(projectMemberRepository).deleteAllByProjectId(1L);
        verify(projectInterviewAnswerRepository).deleteAllByProjectId(1L);
        verify(projectRepository).deleteById(1L);
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트면 NotFoundException")
    void 프로젝트_삭제_존재하지_않음() {
        given(projectRepository.existsById(999L)).willReturn(false);

        assertThatThrownBy(() -> projectDeletionService.deleteProject(999L, 10L))
                .isInstanceOf(NotFoundException.class);

        verify(projectMemberRepository, never()).deleteAllByProjectId(999L);
        verify(projectInterviewAnswerRepository, never()).deleteAllByProjectId(999L);
        verify(projectRepository, never()).deleteById(999L);
    }

    @Test
    @DisplayName("요청자가 리더가 아니면 NotProjectLeaderException, 삭제는 일어나지 않는다")
    void 프로젝트_삭제_리더_아님() {
        given(projectRepository.existsById(1L)).willReturn(true);
        willThrow(new NotProjectLeaderException(20L))
                .given(projectMemberService).requireLeader(1L, 20L);

        assertThatThrownBy(() -> projectDeletionService.deleteProject(1L, 20L))
                .isInstanceOf(NotProjectLeaderException.class);

        verify(projectMemberRepository, never()).deleteAllByProjectId(1L);
        verify(projectInterviewAnswerRepository, never()).deleteAllByProjectId(1L);
        verify(projectRepository, never()).deleteById(1L);
    }
}
