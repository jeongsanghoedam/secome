package com.ssafy.secome.project.application;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.security.SecureRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ProjectInviteCodeService {

    // 0/O, 1/I/L 처럼 헷갈리는 문자를 뺀 31자. 코드를 구두로 불러주거나 손으로
    // 옮겨 적는 상황을 고려한 문자셋이다.
    private static final String CODE_CHARSET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;
    private static final int MAX_GENERATE_ATTEMPTS = 5;

    private final SecureRandom random = new SecureRandom();

    private final ProjectRepository projectRepository;
    private final ProjectMemberRepository projectMemberRepository;
    private final ProjectMemberService projectMemberService;

    // 프로젝트 멤버라면 누구나 현재 초대 코드를 조회할 수 있다(리더가 자리에 없어도
    // 다른 멤버가 코드를 꺼내 초대할 수 있도록). 재발급은 여전히 리더 전용.
    // 미발급 상태면 null(404 아님 — 프로젝트의 정상 상태).
    @Transactional(readOnly = true)
    public String getInviteCode(Long projectId, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        projectMemberService.requireMember(projectId, requesterId);

        return project.getInviteCode();
    }

    // 리더가 초대 코드를 (재)발급한다. 호출할 때마다 새 코드로 덮어써 기존 코드는 즉시 무효화된다.
    @Transactional
    public String issueInviteCode(Long projectId, Long requesterId) {
        Project project = projectRepository.findById(projectId)
                .orElseThrow(() -> new ProjectNotFoundException(projectId));
        projectMemberService.requireLeader(projectId, requesterId);

        project.issueInviteCode(generateUniqueCode());
        return project.getInviteCode();
    }

    // 초대 코드를 아는 사람이 스스로 합류한다(별도 권한 없음 — 코드를 아는 것이 곧 자격).
    // 코드로 프로젝트 행을 잠근 뒤 중복·정원을 검사해야 "마지막 한 자리에 둘이 동시 합류"를 막는다.
    @Transactional
    public ProjectMember joinByInviteCode(JoinProjectCommand command) {
        Project project = projectRepository.findByInviteCode(command.inviteCode())
                .orElseThrow(() -> new InvalidInviteCodeException(command.inviteCode()));

        if (projectMemberRepository.existsByProjectIdAndMemberId(project.getId(), command.requesterId())) {
            throw new DuplicateProjectMemberException(command.requesterId());
        }
        if (projectMemberRepository.countByProjectId(project.getId()) >= ProjectMemberService.MAX_MEMBER_COUNT) {
            throw new ProjectMemberLimitExceededException(project.getId());
        }

        return projectMemberService.registerMember(project.getId(), command.requesterId());
    }

    // exists 확인 후 할당이라 그 틈에 다른 요청이 같은 코드를 먼저 가져갈 수 있지만,
    // UNIQUE 제약이 최종 방어선이다. 충돌 확률은 사실상 0에 가깝다(31^8 공간).
    private String generateUniqueCode() {
        for (int attempt = 0; attempt < MAX_GENERATE_ATTEMPTS; attempt++) {
            String candidate = generateCode();
            if (!projectRepository.existsByInviteCode(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("초대 코드 생성에 반복적으로 실패했습니다.");
    }

    String generateCode() {
        StringBuilder code = new StringBuilder(CODE_LENGTH);
        for (int i = 0; i < CODE_LENGTH; i++) {
            code.append(CODE_CHARSET.charAt(random.nextInt(CODE_CHARSET.length())));
        }
        return code.toString();
    }
}
