package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.global.WebSocketSessionRegistry;
import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.member.application.MemberResult;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ProjectMemberQueryServiceTest {

    private static final Long PROJECT_ID = 1L;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private MemberQueryService memberQueryService;

    @Mock
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @InjectMocks
    private ProjectMemberQueryService projectMemberQueryService;

    @Test
    @DisplayName("멤버십의 역할과 회원 프로필을 합쳐서 가입순으로 반환한다")
    void 멤버_목록_조회() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMemberRepository.existsByProjectIdAndMemberId(PROJECT_ID, 1L)).willReturn(true);
        given(projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(PROJECT_ID)).willReturn(List.of(
                ProjectMember.leader(PROJECT_ID, 1L),
                ProjectMember.member(PROJECT_ID, 2L)
        ));
        given(memberQueryService.getMembers(List.of(1L, 2L))).willReturn(List.of(
                member(1L, "ssafy@ssafy.com", "secome"),
                member(2L, "team_member@ssafy.com", "ssecome")
        ));
        given(webSocketSessionRegistry.onlineMemberIds(List.of(1L, 2L))).willReturn(Set.of()); // 아무도 접속 안 함

        List<ProjectMemberSummary> members = projectMemberQueryService.getMembers(PROJECT_ID, 1L);

        assertThat(members)
                .extracting(ProjectMemberSummary::memberId, ProjectMemberSummary::email,
                        ProjectMemberSummary::name, ProjectMemberSummary::role, ProjectMemberSummary::online)
                .containsExactly(
                        tuple(1L, "ssafy@ssafy.com", "secome", ProjectRole.LEADER, false),
                        tuple(2L, "team_member@ssafy.com", "ssecome", ProjectRole.MEMBER, false)
                );
    }

    @Test
    @DisplayName("WS 세션을 가진 멤버에게만 online 이 붙는다")
    void 온라인_부착() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMemberRepository.existsByProjectIdAndMemberId(PROJECT_ID, 1L)).willReturn(true);
        given(projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(PROJECT_ID)).willReturn(List.of(
                ProjectMember.leader(PROJECT_ID, 1L),
                ProjectMember.member(PROJECT_ID, 2L)
        ));
        given(memberQueryService.getMembers(List.of(1L, 2L))).willReturn(List.of(
                member(1L, "ssafy@ssafy.com", "secome"),
                member(2L, "team_member@ssafy.com", "ssecome")
        ));
        given(webSocketSessionRegistry.onlineMemberIds(List.of(1L, 2L))).willReturn(Set.of(2L));

        List<ProjectMemberSummary> members = projectMemberQueryService.getMembers(PROJECT_ID, 1L);

        assertThat(members)
                .extracting(ProjectMemberSummary::memberId, ProjectMemberSummary::online)
                .containsExactly(tuple(1L, false), tuple(2L, true));
    }

    @Test
    @DisplayName("회원 정보가 없어도 멤버십은 목록에서 빠지지 않고 프로필만 비어 나온다")
    void 멤버_목록_프로필_없음() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMemberRepository.existsByProjectIdAndMemberId(PROJECT_ID, 1L)).willReturn(true);
        given(projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(PROJECT_ID))
                .willReturn(List.of(ProjectMember.leader(PROJECT_ID, 1L)));
        given(memberQueryService.getMembers(List.of(1L))).willReturn(List.of());
        given(webSocketSessionRegistry.onlineMemberIds(List.of(1L))).willReturn(Set.of(1L));

        List<ProjectMemberSummary> members = projectMemberQueryService.getMembers(PROJECT_ID, 1L);

        assertThat(members).hasSize(1);
        assertThat(members.get(0).memberId()).isEqualTo(1L);
        assertThat(members.get(0).role()).isEqualTo(ProjectRole.LEADER);
        assertThat(members.get(0).email()).isNull();
        assertThat(members.get(0).online()).isTrue(); // 프로필이 없어도 온라인은 붙는다
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트면 멤버를 조회하기도 전에 NotFoundException")
    void 멤버_목록_프로젝트_없음() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(false);

        assertThatThrownBy(() -> projectMemberQueryService.getMembers(PROJECT_ID, 1L))
                .isInstanceOf(NotFoundException.class);

        verify(projectMemberRepository, never()).findByProjectIdOrderByJoinedAtAsc(any());
    }

    @Test
    @DisplayName("요청자가 이 프로젝트의 멤버가 아니면 NotProjectMemberException")
    void 멤버_목록_요청자_멤버_아님() {
        given(projectRepository.existsById(PROJECT_ID)).willReturn(true);
        given(projectMemberRepository.existsByProjectIdAndMemberId(PROJECT_ID, 99L)).willReturn(false);

        assertThatThrownBy(() -> projectMemberQueryService.getMembers(PROJECT_ID, 99L))
                .isInstanceOf(NotProjectMemberException.class);

        verify(projectMemberRepository, never()).findByProjectIdOrderByJoinedAtAsc(any());
    }

    private MemberResult member(Long id, String email, String name) {
        return new MemberResult(id, email, name, "https://example.com/profiles/" + id + ".jpg", Instant.EPOCH);
    }
}
