package com.ssafy.secome.project.application;

import com.ssafy.secome.chat.application.ChatRoomProvisioningService;
import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRole;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectMemberService {

    private static final int MAX_MEMBER_COUNT = 10;

    private final ProjectMemberRepository projectMemberRepository;
    private final MemberQueryService memberQueryService;
    private final ChatRoomProvisioningService chatRoomProvisioningService;

    // 리더가 새 멤버를 추가한다. 리더 권한 → 대상 회원 존재 → 중복 → 정원 순으로 검증
    @Transactional
    public ProjectMember addMember(AddProjectMemberCommand command) {
        requireLeader(command.projectId(), command.requesterId());
        memberQueryService.getMember(command.newMemberId());

        if (projectMemberRepository.existsByProjectIdAndMemberId(command.projectId(), command.newMemberId())) {
            throw new DuplicateProjectMemberException(command.newMemberId());
        }
        if (projectMemberRepository.countByProjectId(command.projectId()) >= MAX_MEMBER_COUNT) {
            throw new ProjectMemberLimitExceededException(command.projectId());
        }

        ProjectMember added = projectMemberRepository.save(
                ProjectMember.member(command.projectId(), command.newMemberId()));
        chatRoomProvisioningService.addMember(command.projectId(), added.getMemberId());
        return added;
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
