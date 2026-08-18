package com.ssafy.secome.project.application;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.global.WebSocketSessionRegistry;
import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.member.application.MemberResult;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectMemberQueryService {

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final MemberQueryService memberQueryService;
    private final WebSocketSessionRegistry webSocketSessionRegistry;

    // 프로젝트 멤버 전원을 역할·프로필과 함께 조회한다. 프로필은 한 번에 모아 읽는다
    @Transactional(readOnly = true)
    public List<ProjectMemberSummary> getMembers(Long projectId, Long requesterId) {
        if (!projectRepository.existsById(projectId)) {
            throw new NotFoundException("존재하지 않는 프로젝트입니다: " + projectId);
        }
        if (!projectMemberRepository.existsByProjectIdAndMemberId(projectId, requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }

        List<ProjectMember> memberships = projectMemberRepository.findByProjectIdOrderByJoinedAtAsc(projectId);
        List<Long> memberIds = memberships.stream().map(ProjectMember::getMemberId).toList();
        Map<Long, MemberResult> profileById = memberQueryService.getMembers(memberIds)
                .stream()
                .collect(Collectors.toMap(MemberResult::memberId, Function.identity()));
        // 인메모리 조회다 — DB 를 타지 않으므로 목록 API 가 매 폴링마다 불러도 부담이 없다
        Set<Long> onlineMemberIds = webSocketSessionRegistry.onlineMemberIds(memberIds);

        return memberships.stream()
                .map(membership -> toSummary(
                        membership,
                        profileById.get(membership.getMemberId()),
                        onlineMemberIds.contains(membership.getMemberId())))
                .toList();
    }

    // 회원 정보가 없어도 멤버십은 사실이므로, 목록에서 빼지 않고 프로필만 비워 내보낸다
    private static ProjectMemberSummary toSummary(ProjectMember membership, MemberResult profile, boolean online) {
        if (profile == null) {
            return new ProjectMemberSummary(membership.getMemberId(), null, null, null, membership.getRole(), online);
        }

        return new ProjectMemberSummary(
                membership.getMemberId(),
                profile.email(),
                profile.name(),
                profile.profileImageUrl(),
                membership.getRole(),
                online
        );
    }
}
