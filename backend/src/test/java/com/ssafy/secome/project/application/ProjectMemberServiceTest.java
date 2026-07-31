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
import com.ssafy.secome.member.application.MemberResult;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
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

    private MemberResult memberResult(Long memberId) {
        return new MemberResult(memberId, "user" + memberId + "@ssafy.com", "이름" + memberId, null, Instant.now());
    }

    @Test
    @DisplayName("리더가 새 멤버들을 추가하면 모두 MEMBER 역할로 저장된다")
    void 멤버_추가_성공() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(memberQueryService.getMembers(List.of(15L, 16L)))
                .willReturn(List.of(memberResult(15L), memberResult(16L)));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 15L)).willReturn(false);
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 16L)).willReturn(false);
        given(projectMemberRepository.countByProjectId(1L)).willReturn(4L);
        given(projectMemberRepository.save(any(ProjectMember.class))).willAnswer(invocation -> invocation.getArgument(0));

        List<ProjectMember> result =
                projectMemberService.addMembers(new AddProjectMemberCommand(1L, 10L, List.of(15L, 16L)));

        assertThat(result).extracting(ProjectMember::getMemberId).containsExactly(15L, 16L);
        assertThat(result).allMatch(member -> member.getRole() == ProjectRole.MEMBER);
        verify(projectMemberRepository, times(2)).save(any(ProjectMember.class));
    }

    @Test
    @DisplayName("요청에 같은 id 가 중복돼 있으면 한 번만 저장한다")
    void 멤버_추가_요청_내_중복_제거() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(memberQueryService.getMembers(List.of(15L))).willReturn(List.of(memberResult(15L)));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 15L)).willReturn(false);
        given(projectMemberRepository.countByProjectId(1L)).willReturn(4L);
        given(projectMemberRepository.save(any(ProjectMember.class))).willAnswer(invocation -> invocation.getArgument(0));

        List<ProjectMember> result =
                projectMemberService.addMembers(new AddProjectMemberCommand(1L, 10L, List.of(15L, 15L)));

        assertThat(result).hasSize(1);
        verify(projectMemberRepository, times(1)).save(any(ProjectMember.class));
    }

    @Test
    @DisplayName("요청자가 리더가 아니면 NotProjectLeaderException")
    void 멤버_추가_요청자가_리더_아님() {
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 20L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> projectMemberService.addMembers(new AddProjectMemberCommand(1L, 20L, List.of(15L))))
                .isInstanceOf(NotProjectLeaderException.class);

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("한 명이라도 이미 프로젝트 멤버면 DuplicateProjectMemberException 이고 아무도 저장되지 않는다")
    void 멤버_추가_중복() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(memberQueryService.getMembers(List.of(15L, 16L)))
                .willReturn(List.of(memberResult(15L), memberResult(16L)));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 15L)).willReturn(false);
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 16L)).willReturn(true);

        assertThatThrownBy(() ->
                projectMemberService.addMembers(new AddProjectMemberCommand(1L, 10L, List.of(15L, 16L))))
                .isInstanceOf(DuplicateProjectMemberException.class);

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("현재 인원 + 추가 인원이 10명을 넘으면 ProjectMemberLimitExceededException 이고 아무도 저장되지 않는다")
    void 멤버_추가_정원_초과() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(memberQueryService.getMembers(List.of(15L, 16L)))
                .willReturn(List.of(memberResult(15L), memberResult(16L)));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 15L)).willReturn(false);
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 16L)).willReturn(false);
        given(projectMemberRepository.countByProjectId(1L)).willReturn(9L);

        assertThatThrownBy(() ->
                projectMemberService.addMembers(new AddProjectMemberCommand(1L, 10L, List.of(15L, 16L))))
                .isInstanceOf(ProjectMemberLimitExceededException.class);

        verify(projectMemberRepository, never()).save(any());
    }

    @Test
    @DisplayName("존재하지 않는 회원(유령 ID)이 섞여 있으면 NotFoundException 이고 아무도 저장되지 않는다")
    void 멤버_추가_존재하지_않는_회원() {
        ProjectMember leader = ProjectMember.leader(1L, 10L);
        given(projectMemberRepository.findByProjectIdAndMemberId(1L, 10L)).willReturn(Optional.of(leader));
        given(memberQueryService.getMembers(List.of(15L, 99999L))).willReturn(List.of(memberResult(15L)));

        assertThatThrownBy(() ->
                projectMemberService.addMembers(new AddProjectMemberCommand(1L, 10L, List.of(15L, 99999L))))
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
