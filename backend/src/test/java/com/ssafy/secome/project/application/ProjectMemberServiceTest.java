package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.chat.application.ChatRoomProvisioningService;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectMemberServiceTest {

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private MemberQueryService memberQueryService;

    // 채팅방 동기화는 ChatRoomProvisioningIntegrationTest 가 본다. 여기서는 호출만 삼킨다.
    @Mock
    private ChatRoomProvisioningService chatRoomProvisioningService;

    @InjectMocks
    private ProjectMemberService projectMemberService;

    @Test
    @DisplayName("리더가 새 멤버를 추가하면 MEMBER 역할로 저장된다")
    void 멤버_추가_성공() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 15L)).willReturn(false);
        given(projectMemberRepository.countByProjectId(1L)).willReturn(4L);
        given(projectMemberRepository.save(any(ProjectMember.class))).willAnswer(invocation -> invocation.getArgument(0));

        ProjectMember result = projectMemberService.addMember(new AddProjectMemberCommand(1L, 10L, 15L));

        ArgumentCaptor<ProjectMember> captor = ArgumentCaptor.forClass(ProjectMember.class);
        verify(projectMemberRepository).save(captor.capture());
        assertThat(captor.getValue().getMemberId()).isEqualTo(15L);
        assertThat(captor.getValue().getRole()).isEqualTo(ProjectRole.MEMBER);
        assertThat(result.getRole()).isEqualTo(ProjectRole.MEMBER);
    }

    @Test
    @DisplayName("요청자가 리더가 아니면 NotProjectLeaderException")
    void 멤버_추가_요청자가_리더_아님() {
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 20L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> projectMemberService.addMember(new AddProjectMemberCommand(1L, 20L, 15L)))
                .isInstanceOf(NotProjectLeaderException.class);

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("이미 프로젝트 멤버인 사람을 추가하려 하면 DuplicateProjectMemberException")
    void 멤버_추가_중복() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 15L)).willReturn(true);

        assertThatThrownBy(() -> projectMemberService.addMember(new AddProjectMemberCommand(1L, 10L, 15L)))
                .isInstanceOf(DuplicateProjectMemberException.class);

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("프로젝트 정원이 10명이면 ProjectMemberLimitExceededException")
    void 멤버_추가_정원_초과() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 15L)).willReturn(false);
        given(projectMemberRepository.countByProjectId(1L)).willReturn(10L);

        assertThatThrownBy(() -> projectMemberService.addMember(new AddProjectMemberCommand(1L, 10L, 15L)))
                .isInstanceOf(ProjectMemberLimitExceededException.class);

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("존재하지 않는 회원(유령 ID)을 추가하려 하면 NotFoundException")
    void 멤버_추가_존재하지_않는_회원() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(memberQueryService.getMember(99999L)).willThrow(new NotFoundException("존재하지 않는 멤버입니다: 99999"));

        assertThatThrownBy(() -> projectMemberService.addMember(new AddProjectMemberCommand(1L, 10L, 99999L)))
                .isInstanceOf(NotFoundException.class);

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("리더가 다른 멤버를 제거하면 삭제된다")
    void 멤버_제거_리더가_남을_제거() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        ProjectMember target = ProjectMember.member(1L, 15L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 15L)).willReturn(Optional.of(target));
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));

        projectMemberService.removeMember(new RemoveProjectMemberCommand(1L, 10L, 15L));

        verify(projectMemberRepository, times(1)).delete(target);
    }

    @Test
    @DisplayName("본인이 탈퇴하면 리더 권한 확인 없이 삭제된다")
    void 멤버_제거_본인_탈퇴() {
        ProjectMember target = ProjectMember.member(1L, 15L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 15L)).willReturn(Optional.of(target));

        projectMemberService.removeMember(new RemoveProjectMemberCommand(1L, 15L, 15L));

        verify(projectMemberRepository, times(1)).delete(target);
        verify(projectMemberRepository, never()).findByProjectIdAndMemberId(1L, 10L);
    }

    @Test
    @DisplayName("대상이 프로젝트 멤버가 아니면 ProjectMemberNotFoundException")
    void 멤버_제거_대상_없음() {
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 15L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> projectMemberService.removeMember(new RemoveProjectMemberCommand(1L, 10L, 15L)))
                .isInstanceOf(ProjectMemberNotFoundException.class);
    }

    @Test
    @DisplayName("대상이 리더면 CannotRemoveLeaderException (본인 탈퇴여도 동일)")
    void 멤버_제거_대상이_리더() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));

        assertThatThrownBy(() -> projectMemberService.removeMember(new RemoveProjectMemberCommand(1L, 10L, 10L)))
                .isInstanceOf(CannotRemoveLeaderException.class);
    }

    @Test
    @DisplayName("리더가 아닌 사람이 남을 제거하려 하면 NotProjectLeaderException")
    void 멤버_제거_요청자가_리더_아님() {
        ProjectMember target = ProjectMember.member(1L, 15L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 15L)).willReturn(Optional.of(target));
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 20L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> projectMemberService.removeMember(new RemoveProjectMemberCommand(1L, 20L, 15L)))
                .isInstanceOf(NotProjectLeaderException.class);

        verify(projectMemberRepository, never()).delete(target);
    }

    @Test
    @DisplayName("registerMember()는 MEMBER 역할로 저장하고 기본 채팅방에도 넣는다")
    void 멤버_등록_성공() {
        given(projectMemberRepository.save(any(ProjectMember.class))).willAnswer(invocation -> invocation.getArgument(0));

        ProjectMember result = projectMemberService.registerMember(1L, 25L);

        assertThat(result.getMemberId()).isEqualTo(25L);
        assertThat(result.getRole()).isEqualTo(ProjectRole.MEMBER);
        verify(chatRoomProvisioningService).addMember(1L, 25L);
    }

    @Test
    @DisplayName("requireMember()는 프로젝트 멤버면 예외를 던지지 않는다")
    void 멤버_확인_성공() {
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 10L)).willReturn(true);

        assertThatCode(() -> projectMemberService.requireMember(1L, 10L)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("requireMember()는 프로젝트 멤버가 아니면 NotProjectMemberException")
    void 멤버_확인_실패() {
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 99L)).willReturn(false);

        assertThatThrownBy(() -> projectMemberService.requireMember(1L, 99L))
                .isInstanceOf(NotProjectMemberException.class);
    }
}
