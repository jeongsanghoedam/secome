package com.ssafy.secome.project.application;

import com.ssafy.secome.chat.application.ChatRoomProvisioningService;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.member.application.MemberResult;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectMemberService {

    // 같은 패키지의 합류(초대 코드) 유스케이스도 같은 정원을 봐야 해서 package-private
    static final int MAX_MEMBER_COUNT = 10;

    private final ProjectMemberRepository projectMemberRepository;
    private final MemberQueryService memberQueryService;
    private final ChatRoomProvisioningService chatRoomProvisioningService;

    // 리더가 새 멤버들을 추가한다. 리더 권한 → 대상 회원 존재 → 중복 → 정원 순으로 검증.
    // 한 트랜잭션이라 하나라도 실패하면 전체가 거부된다 — 건건이 요청하면 정원 검사가 요청 사이에 끼어들 수 있다
    @Transactional
    public List<ProjectMember> addMembers(AddProjectMemberCommand command) {
        requireLeader(command.projectId(), command.requesterId());

        List<Long> newMemberIds = command.newMemberIds().stream().distinct().toList();

        Set<Long> foundIds = memberQueryService.getMembers(newMemberIds).stream()
                .map(MemberResult::memberId)
                .collect(Collectors.toSet());
        for (Long memberId : newMemberIds) {
            if (!foundIds.contains(memberId)) {
                throw new NotFoundException("존재하지 않는 멤버입니다: " + memberId);
            }
            if (projectMemberRepository.existsByProjectIdAndMemberId(command.projectId(), memberId)) {
                throw new DuplicateProjectMemberException(memberId);
            }
        }
        if (projectMemberRepository.countByProjectId(command.projectId()) + newMemberIds.size() > MAX_MEMBER_COUNT) {
            throw new ProjectMemberLimitExceededException(command.projectId());
        }

        return newMemberIds.stream()
                .map(memberId -> registerMember(command.projectId(), memberId))
                .toList();
    }

    // 리더가 멤버를 내보내거나, 본인이 탈퇴한다. 리더 자신은 대상이 될 수 없다
    @Transactional
    public void removeMember(RemoveProjectMemberCommand command) {
        ProjectMember target = projectMemberRepository
                .findByProjectIdAndMemberId(command.projectId(), command.targetMemberId())
                .orElseThrow(() -> new ProjectMemberNotFoundException(command.targetMemberId()));

        if (target.getRole() == ProjectRole.LEADER) {
            throw new CannotRemoveLeaderException(command.targetMemberId());
        }

        boolean isSelfLeave = command.requesterId().equals(command.targetMemberId());
        if (!isSelfLeave) {
            requireLeader(command.projectId(), command.requesterId());
        }

        projectMemberRepository.delete(target);
        chatRoomProvisioningService.removeMember(command.projectId(), command.targetMemberId());
    }

    // 멤버로 등록하고 기본 채팅방까지 넣는다 — 합류 경로가 여럿(리더 추가/초대 코드)이라
    // 부수효과는 여기 한 곳에만 둔다. 중복·정원 검사는 부르는 쪽 책임(락 유무가 경로마다 다름)
    ProjectMember registerMember(Long projectId, Long memberId) {
        ProjectMember saved = projectMemberRepository.save(ProjectMember.member(projectId, memberId));
        chatRoomProvisioningService.addMember(projectId, saved.getMemberId());
        return saved;
    }

    // 요청자가 이 프로젝트의 리더인지 확인 (같은 패키지의 다른 서비스에서도 재사용)
    void requireLeader(Long projectId, Long requesterId) {
        ProjectMember requester = projectMemberRepository.findByProjectIdAndMemberId(projectId, requesterId)
                .orElseThrow(() -> new NotProjectLeaderException(requesterId));
        if (requester.getRole() != ProjectRole.LEADER) {
            throw new NotProjectLeaderException(requesterId);
        }
    }

    // 요청자가 이 프로젝트의 멤버(리더 포함)인지 확인 (같은 패키지의 다른 서비스에서도 재사용)
    void requireMember(Long projectId, Long requesterId) {
        if (!projectMemberRepository.existsByProjectIdAndMemberId(projectId, requesterId)) {
            throw new NotProjectMemberException(requesterId);
        }
    }
}
