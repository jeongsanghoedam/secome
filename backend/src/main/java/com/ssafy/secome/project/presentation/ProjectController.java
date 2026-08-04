package com.ssafy.secome.project.presentation;

import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.member.application.MemberResult;
import com.ssafy.secome.project.application.ChangeProjectImageCommand;
import com.ssafy.secome.project.application.MyProjectResult;
import com.ssafy.secome.project.application.ProjectCreationService;
import com.ssafy.secome.project.application.ProjectDeletionService;
import com.ssafy.secome.project.application.ProjectDetailResult;
import com.ssafy.secome.project.application.ProjectImageService;
import com.ssafy.secome.project.application.ProjectInterviewAppendService;
import com.ssafy.secome.project.application.ProjectInviteCodeService;
import com.ssafy.secome.project.application.ProjectMemberQueryService;
import com.ssafy.secome.project.application.ProjectMemberService;
import com.ssafy.secome.project.application.ProjectMemberSummary;
import com.ssafy.secome.project.application.ProjectQueryService;
import com.ssafy.secome.project.application.ProjectUpdateService;
import com.ssafy.secome.project.application.RemoveProjectMemberCommand;
import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectRole;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/projects")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectCreationService projectCreationService;
    private final ProjectQueryService projectQueryService;
    private final ProjectMemberService projectMemberService;
    private final ProjectMemberQueryService projectMemberQueryService;
    private final ProjectDeletionService projectDeletionService;
    private final ProjectUpdateService projectUpdateService;
    private final ProjectInviteCodeService projectInviteCodeService;
    private final ProjectInterviewAppendService projectInterviewAppendService;
    private final ProjectImageService projectImageService;
    private final MemberQueryService memberQueryService;

    @PostMapping
    public ResponseEntity<ProjectResponse> createProject(
            @AuthenticationPrincipal Long memberId,
            @Valid @RequestBody CreateProjectRequest request
    ) {
        Project project = projectCreationService.createProject(request.toCommand(memberId));
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectResponse.from(project, ProjectRole.LEADER));
    }

    // 내 프로젝트 목록 조회
    @GetMapping("/me")
    public ResponseEntity<List<MyProjectResult>> getMyProjects(
            @AuthenticationPrincipal Long memberId
    ) {
        return ResponseEntity.ok(projectQueryService.findMyProjects(memberId));
    }

    // 프로젝트 상세 조회
    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectDetailResult> getProject(
            @PathVariable Long projectId
    ) {
        return ResponseEntity.ok(projectQueryService.getProjectDetail(projectId));
    }

    // 프로젝트 정보 수정 (리더만 가능)
    @PatchMapping("/{projectId}")
    public ResponseEntity<ProjectResponse> updateProject(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId,
            @Valid @RequestBody UpdateProjectRequest request
    ) {
        Project project = projectUpdateService.updateProject(request.toCommand(projectId, requesterId));
        return ResponseEntity.ok(ProjectResponse.from(project, ProjectRole.LEADER));
    }

    // 대표 이미지 등록·교체 (프로젝트 멤버 누구나). 이미 있으면 새 파일로 바꾸고 옛 파일을 지운다.
    @PatchMapping(value = "/{projectId}/image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProjectImageResponse> changeProjectImage(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId,
            @RequestPart("image") MultipartFile image
    ) {
        URI imageUrl = projectImageService.changeImage(
                new ChangeProjectImageCommand(projectId, requesterId, readBytes(image)));
        return ResponseEntity.ok(ProjectImageResponse.from(imageUrl));
    }

    // 형식·크기 검증은 도메인이 바이트를 보고 한다. 여기서는 HTTP 를 벗기는 일만 하므로
    // 파일이 비었는지도 보지 않는다 — ProjectImage.of 가 거부한다.
    //
    // 요청 본문을 읽다 끊기는 것은 우리가 예상한 실패가 아니라 그대로 500 으로 올린다.
    private byte[] readBytes(MultipartFile image) {
        try {
            return image.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException("업로드된 파일을 읽지 못했습니다.", e);
        }
    }

    // 프로젝트원 추가 (리더만 가능, 최대 10명). 여러 명을 한 번에 추가하며 하나라도 실패하면 전체가 거부된다
    @PostMapping("/{projectId}/members")
    public ResponseEntity<List<ProjectMemberResponse>> addMembers(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId,
            @Valid @RequestBody AddProjectMemberRequest request
    ) {
        List<ProjectMember> added = projectMemberService.addMembers(request.toCommand(projectId, requesterId));
        Map<Long, MemberResult> profiles = memberQueryService
                .getMembers(added.stream().map(ProjectMember::getMemberId).toList()).stream()
                .collect(Collectors.toMap(MemberResult::memberId, Function.identity()));
        return ResponseEntity.status(HttpStatus.CREATED).body(added.stream()
                .map(member -> ProjectMemberResponse.from(member, profiles.get(member.getMemberId())))
                .toList());
    }

    // 프로젝트 멤버 목록 조회 (역할·프로필 포함). 요청자도 이 프로젝트의 멤버여야 한다
    @GetMapping("/{projectId}/members")
    public ResponseEntity<List<ProjectMemberListResponse>> getMembers(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId
    ) {
        List<ProjectMemberSummary> members = projectMemberQueryService.getMembers(projectId, requesterId);
        return ResponseEntity.ok(members.stream().map(ProjectMemberListResponse::from).toList());
    }

    // 프로젝트원 제거 (리더는 남을 내보내기, 본인은 탈퇴만 가능. 리더 자신은 대상 불가)
    @DeleteMapping("/{projectId}/members/{memberId}")
    public ResponseEntity<Void> removeMember(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId,
            @PathVariable Long memberId
    ) {
        projectMemberService.removeMember(new RemoveProjectMemberCommand(projectId, requesterId, memberId));
        return ResponseEntity.noContent().build();
    }

    // 현재 초대 코드 조회 (프로젝트 멤버면 누구나). 미발급이면 inviteCode: null (404 아님)
    @GetMapping("/{projectId}/invite-code")
    public ResponseEntity<InviteCodeResponse> getInviteCode(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId
    ) {
        String inviteCode = projectInviteCodeService.getInviteCode(projectId, requesterId);
        return ResponseEntity.ok(new InviteCodeResponse(inviteCode));
    }

    // 초대 코드 재발급 (리더만 가능). 호출마다 새 코드로 교체, 기존 코드는 즉시 무효화
    @PostMapping("/{projectId}/invite-code")
    public ResponseEntity<InviteCodeResponse> issueInviteCode(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId
    ) {
        String inviteCode = projectInviteCodeService.issueInviteCode(projectId, requesterId);
        return ResponseEntity.ok(new InviteCodeResponse(inviteCode));
    }

    // 초대 코드로 합류 (인증 회원 누구나). 정적 경로라 /{projectId} 패턴보다 먼저 매칭된다
    @PostMapping("/join")
    public ResponseEntity<ProjectMemberResponse> joinProject(
            @AuthenticationPrincipal Long requesterId,
            @Valid @RequestBody JoinProjectRequest request
    ) {
        ProjectMember joined = projectInviteCodeService.joinByInviteCode(request.toCommand(requesterId));
        MemberResult profile = memberQueryService.getMember(joined.getMemberId());
        return ResponseEntity.status(HttpStatus.CREATED).body(ProjectMemberResponse.from(joined, profile));
    }

    // 프로젝트 삭제 (리더만 가능). project_member까지만 지움, meeting/document는 범위 밖
    @DeleteMapping("/{projectId}")
    public ResponseEntity<Void> deleteProject(
            @AuthenticationPrincipal Long requesterId,
            @PathVariable Long projectId
    ) {
        projectDeletionService.deleteProject(projectId, requesterId);
        return ResponseEntity.noContent().build();
    }

    /**
     * 추가 조사 라운드의 문답을 이어 붙인다 (리더만 가능).
     *
     * <p>이번 라운드에 <b>노출된 질문 전부</b>를 보낸다 — 답을 건너뛴 질문도 함께다. 그래야 AI 가
     * 이미 물어본 질문임을 알고 다시 추천하지 않는다. 빈 {@code answerText} 는 오류가 아니라
     * "건너뜀" 표시다.
     *
     * <p>같은 배치를 두 번 보내도 결과가 같다(멱등). <b>409 를 받으면 같은 배치를 자동 재전송하지
     * 말 것</b> — 추천 응답의 개수는 조회 시점 스냅샷이라 그 사이 상한이 찼을 수 있다. 라운드를
     * 끝내거나 추천부터 다시 시작한다.
     */
    @Operation(summary = "인터뷰 문답 추가")
    @ApiResponses({
            @ApiResponse(
                    responseCode = "201",
                    description = "추가 성공 (중복만 보낸 no-op 포함)",
                    content = @Content(schema = @Schema(implementation = AppendInterviewAnswersResponse.class))
            ),
            @ApiResponse(responseCode = "400", description = "COMMON_001: 빈 배열·null 원소·질문 공백·길이 초과"),
            @ApiResponse(responseCode = "403", description = "PROJECT_001: 이 프로젝트의 리더가 아님"),
            @ApiResponse(responseCode = "404", description = "PROJECT_007: 해당 projectId의 프로젝트를 찾을 수 없음"),
            @ApiResponse(responseCode = "409", description = "PROJECT_011: 인터뷰 문답이 프로젝트당 최대 30개를 넘음")
    })
    @PostMapping("/{projectId}/interview-answers")
    public ResponseEntity<AppendInterviewAnswersResponse> appendInterviewAnswers(
            @PathVariable Long projectId,
            @AuthenticationPrincipal Long requesterId,
            @Valid @RequestBody AppendInterviewAnswersRequest request
    ) {
        int totalCount = projectInterviewAppendService.appendAnswers(
                projectId, requesterId, request.toCommands());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new AppendInterviewAnswersResponse(totalCount));
    }
}
