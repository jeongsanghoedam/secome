package com.ssafy.secome.project.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.member.application.MemberQueryService;
import com.ssafy.secome.member.application.MemberResult;
import com.ssafy.secome.project.application.CannotRemoveLeaderException;
import com.ssafy.secome.project.application.ChangeProjectImageCommand;
import com.ssafy.secome.project.application.CreateProjectCommand;
import com.ssafy.secome.project.application.CreateProjectCommand.InterviewAnswerCommand;
import com.ssafy.secome.project.application.DuplicateProjectMemberException;
import com.ssafy.secome.project.application.InvalidInviteCodeException;
import com.ssafy.secome.project.application.MyProjectResult;
import com.ssafy.secome.project.application.NotProjectLeaderException;
import com.ssafy.secome.project.application.ProjectCreationService;
import com.ssafy.secome.project.application.ProjectDeletionService;
import com.ssafy.secome.project.application.ProjectDetailResult;
import com.ssafy.secome.project.application.InterviewAnswerLimitExceededException;
import com.ssafy.secome.project.application.ProjectImageService;
import com.ssafy.secome.project.application.ProjectInterviewAppendService;
import com.ssafy.secome.project.application.ProjectInviteCodeService;
import com.ssafy.secome.project.application.ProjectMemberLimitExceededException;
import com.ssafy.secome.project.application.ProjectMemberNotFoundException;
import com.ssafy.secome.project.application.ProjectMemberQueryService;
import com.ssafy.secome.project.application.ProjectMemberService;
import com.ssafy.secome.project.application.ProjectMemberSummary;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.project.application.ProjectQueryService;
import com.ssafy.secome.project.application.ProjectUpdateService;
import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectImageTooLargeException;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectRole;
import com.ssafy.secome.project.domain.UnsupportedProjectImageTypeException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProjectController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectCreationService projectCreationService;

    @MockitoBean
    private ProjectQueryService projectQueryService;

    @MockitoBean
    private ProjectMemberService projectMemberService;

    @MockitoBean
    private ProjectMemberQueryService projectMemberQueryService;

    @MockitoBean
    private ProjectDeletionService projectDeletionService;

    @MockitoBean
    private ProjectUpdateService projectUpdateService;

    @MockitoBean
    private ProjectInviteCodeService projectInviteCodeService;

    @MockitoBean
    private ProjectInterviewAppendService projectInterviewAppendService;

    @MockitoBean
    private ProjectImageService projectImageService;

    @MockitoBean
    private MemberQueryService memberQueryService;

    @Test
    @DisplayName("POST /projects 는 질문 원문과 답변을 그대로 커맨드에 실어 넘긴다")
    void 생성_질문원문_201() throws Exception {
        when(projectCreationService.createProject(any()))
                .thenReturn(Project.create(7L, "정상회담 MVP", "설명"));

        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"정상회담 MVP","description":"설명","interviewAnswers":[
                                  {"questionText":"이 프로젝트로 해결하려는 문제는 무엇인가요?","answerText":"회의록 정리가 오래 걸린다"}
                                ]}
                                """))
                .andExpect(status().isCreated());

        ArgumentCaptor<CreateProjectCommand> captor = ArgumentCaptor.forClass(CreateProjectCommand.class);
        verify(projectCreationService).createProject(captor.capture());
        assertThat(captor.getValue().interviewAnswers())
                .extracting(InterviewAnswerCommand::questionText, InterviewAnswerCommand::answerText)
                .containsExactly(tuple("이 프로젝트로 해결하려는 문제는 무엇인가요?", "회의록 정리가 오래 걸린다"));
    }

    @Test
    @DisplayName("POST /projects 는 questionText 가 비면 400 COMMON_001")
    void 생성_질문원문_공백_400() throws Exception {
        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"정상회담 MVP","interviewAnswers":[{"questionText":" ","answerText":"답변"}]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("POST /projects 는 answerText 가 1,000자를 넘으면 400 COMMON_001")
    void 생성_답변_길이초과_400() throws Exception {
        String longAnswer = "가".repeat(1001);
        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"정상회담 MVP","interviewAnswers":[{"questionText":"질문","answerText":"%s"}]}
                                """.formatted(longAnswer)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("POST /projects 는 인터뷰 답변이 빈 배열이어도 201 로 생성한다")
    void 생성_인터뷰_빈배열_201() throws Exception {
        when(projectCreationService.createProject(any()))
                .thenReturn(Project.create(7L, "정상회담 MVP", "설명"));

        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"정상회담 MVP","description":"설명","interviewAnswers":[]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectName").value("정상회담 MVP"));
    }

    @Test
    @DisplayName("POST /projects 는 interviewAnswers 를 아예 보내지 않아도 201 로 생성한다")
    void 생성_인터뷰_없음_201() throws Exception {
        when(projectCreationService.createProject(any()))
                .thenReturn(Project.create(7L, "정상회담 MVP", "설명"));

        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"정상회담 MVP","description":"설명"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectName").value("정상회담 MVP"));
    }

    @Test
    @DisplayName("POST /projects 는 projectName 이 없으면 400 COMMON_001")
    void 생성_이름_없음_400() throws Exception {
        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"설명","interviewAnswers":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("POST /projects 는 projectName 이 150자를 넘으면 400 COMMON_001")
    void 생성_이름_길이초과_400() throws Exception {
        String tooLong = "a".repeat(151);

        mockMvc.perform(post("/projects")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectName\":\"" + tooLong + "\",\"description\":\"설명\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("GET /me 는 200 과 내 프로젝트 목록을 반환한다")
    void 목록_조회_200() throws Exception {
        when(projectQueryService.findMyProjects(any())).thenReturn(List.of(
                new MyProjectResult(1L, "정상회담 MVP", ProjectRole.LEADER,
                        "https://secome.io/upload/projects/1/image/abc.png")
        ));

        mockMvc.perform(get("/projects/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectId").value(1))
                .andExpect(jsonPath("$[0].projectName").value("정상회담 MVP"))
                .andExpect(jsonPath("$[0].role").value("LEADER"))
                .andExpect(jsonPath("$[0].imageUrl").value("https://secome.io/upload/projects/1/image/abc.png"));
    }

    @Test
    @DisplayName("GET /me 는 소속된 프로젝트가 없으면 200 과 빈 배열을 반환한다")
    void 목록_조회_빈결과_200() throws Exception {
        when(projectQueryService.findMyProjects(any())).thenReturn(List.of());

        mockMvc.perform(get("/projects/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("GET /{projectId} 는 200 과 프로젝트 상세 정보를 반환한다")
    void 상세_조회_200() throws Exception {
        when(projectQueryService.getProjectDetail(1L)).thenReturn(
                new ProjectDetailResult(1L, "정상회담 MVP", "설명",
                        "https://secome.io/upload/projects/1/image/abc.png",
                        4L, 7L, Instant.parse("2026-07-16T16:32:00Z"))
        );

        mockMvc.perform(get("/projects/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.projectName").value("정상회담 MVP"))
                .andExpect(jsonPath("$.imageUrl").value("https://secome.io/upload/projects/1/image/abc.png"))
                .andExpect(jsonPath("$.memberCount").value(4))
                .andExpect(jsonPath("$.createdBy").value(7));
    }

    @Test
    @DisplayName("PATCH /{projectId}/image 는 200 과 만료 없는 이미지 주소를 반환한다")
    void 대표_이미지_교체_200() throws Exception {
        when(projectImageService.changeImage(any()))
                .thenReturn(URI.create("https://secome.io/upload/projects/1/image/abc.png"));

        mockMvc.perform(multipart(HttpMethod.PATCH, "/projects/1/image")
                        .file(new MockMultipartFile("image", "logo.png", "image/png", new byte[] {1, 2, 3})))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value("https://secome.io/upload/projects/1/image/abc.png"));
    }

    @Test
    @DisplayName("PATCH /{projectId}/image 는 요청 바이트를 그대로 커맨드에 실어 넘긴다")
    void 대표_이미지_커맨드_전달() throws Exception {
        when(projectImageService.changeImage(any()))
                .thenReturn(URI.create("https://secome.io/upload/k"));

        mockMvc.perform(multipart(HttpMethod.PATCH, "/projects/1/image")
                        .file(new MockMultipartFile("image", "logo.png", "image/png", new byte[] {9, 8})))
                .andExpect(status().isOk());

        ArgumentCaptor<ChangeProjectImageCommand> captor =
                ArgumentCaptor.forClass(ChangeProjectImageCommand.class);
        verify(projectImageService).changeImage(captor.capture());
        assertThat(captor.getValue().projectId()).isEqualTo(1L);
        assertThat(captor.getValue().bytes()).containsExactly(9, 8);
    }

    @Test
    @DisplayName("PATCH /{projectId}/image 는 image 파트가 없으면 400 COMMON_001")
    void 대표_이미지_파트_누락_400() throws Exception {
        mockMvc.perform(multipart(HttpMethod.PATCH, "/projects/1/image")
                        .file(new MockMultipartFile("wrongName", "logo.png", "image/png", new byte[] {1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("PATCH /{projectId}/image 는 멤버가 아니면 403 PROJECT_006")
    void 대표_이미지_비멤버_403() throws Exception {
        when(projectImageService.changeImage(any()))
                .thenThrow(new com.ssafy.secome.project.application.NotProjectMemberException(10L));

        mockMvc.perform(multipart(HttpMethod.PATCH, "/projects/1/image")
                        .file(new MockMultipartFile("image", "logo.png", "image/png", new byte[] {1})))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_006"));
    }

    @Test
    @DisplayName("PATCH /{projectId}/image 는 이미지가 아니면 400 PROJECT_009")
    void 대표_이미지_형식_400() throws Exception {
        when(projectImageService.changeImage(any()))
                .thenThrow(new UnsupportedProjectImageTypeException());

        mockMvc.perform(multipart(HttpMethod.PATCH, "/projects/1/image")
                        .file(new MockMultipartFile("image", "x.png", "image/png", new byte[] {1})))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("PROJECT_009"));
    }

    @Test
    @DisplayName("PATCH /{projectId}/image 는 5MB 를 넘으면 413 PROJECT_010")
    void 대표_이미지_용량_413() throws Exception {
        when(projectImageService.changeImage(any()))
                .thenThrow(new ProjectImageTooLargeException(6_000_000));

        mockMvc.perform(multipart(HttpMethod.PATCH, "/projects/1/image")
                        .file(new MockMultipartFile("image", "big.png", "image/png", new byte[] {1})))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PROJECT_010"));
    }

    @Test
    @DisplayName("GET /{projectId} 는 존재하지 않는 프로젝트면 404 PROJECT_007")
    void 상세_조회_없음_404() throws Exception {
        when(projectQueryService.getProjectDetail(999L))
                .thenThrow(new ProjectNotFoundException(999L));

        mockMvc.perform(get("/projects/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    @Test
    @DisplayName("PATCH /{projectId} 는 200 과 수정된 프로젝트 정보를 반환한다")
    void 수정_200() throws Exception {
        when(projectUpdateService.updateProject(any()))
                .thenReturn(Project.create(7L, "새 이름", "새 설명"));

        mockMvc.perform(patch("/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"새 이름","description":"새 설명"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectName").value("새 이름"))
                .andExpect(jsonPath("$.description").value("새 설명"));
    }

    @Test
    @DisplayName("PATCH /{projectId} 는 projectName 이 없으면 400 COMMON_001")
    void 수정_이름_없음_400() throws Exception {
        mockMvc.perform(patch("/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"description":"새 설명"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("PATCH /{projectId} 는 projectName 이 150자를 넘으면 400 COMMON_001")
    void 수정_이름_길이초과_400() throws Exception {
        String tooLong = "a".repeat(151);

        mockMvc.perform(patch("/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectName\":\"" + tooLong + "\",\"description\":\"새 설명\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("PATCH /{projectId} 는 요청자가 리더가 아니면 403 PROJECT_001")
    void 수정_리더_아님_403() throws Exception {
        doThrow(new NotProjectLeaderException(1L)).when(projectUpdateService).updateProject(any());

        mockMvc.perform(patch("/projects/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"새 이름","description":"새 설명"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_001"));
    }

    @Test
    @DisplayName("PATCH /{projectId} 는 존재하지 않는 프로젝트면 404 PROJECT_007")
    void 수정_없음_404() throws Exception {
        doThrow(new ProjectNotFoundException(999L)).when(projectUpdateService).updateProject(any());

        mockMvc.perform(patch("/projects/999")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"projectName":"새 이름","description":"새 설명"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    @Test
    @DisplayName("POST /{projectId}/members 는 추가된 멤버 배열과 201 을 반환한다")
    void 멤버_추가_201() throws Exception {
        when(projectMemberService.addMembers(any())).thenReturn(List.of(
                ProjectMember.member(1L, 15L),
                ProjectMember.member(1L, 16L)));
        when(memberQueryService.getMembers(any())).thenReturn(List.of(
                new MemberResult(15L, "a@ssafy.com", "에이", null, Instant.parse("2026-07-16T07:45:00Z")),
                new MemberResult(16L, "b@ssafy.com", "비", null, Instant.parse("2026-07-16T07:45:00Z"))));

        mockMvc.perform(post("/projects/1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberIds":[15,16]}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$[0].memberId").value(15))
                .andExpect(jsonPath("$[0].name").value("에이"))
                .andExpect(jsonPath("$[0].role").value("MEMBER"))
                .andExpect(jsonPath("$[1].memberId").value(16));
    }

    @Test
    @DisplayName("POST /{projectId}/members 는 memberIds 가 비어 있으면 400 COMMON_001")
    void 멤버_추가_빈_배열_400() throws Exception {
        mockMvc.perform(post("/projects/1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberIds":[]}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("POST /{projectId}/members 는 정원을 넘으면 409 PROJECT_003")
    void 멤버_추가_정원_초과_409() throws Exception {
        when(projectMemberService.addMembers(any())).thenThrow(new ProjectMemberLimitExceededException(1L));

        mockMvc.perform(post("/projects/1/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"memberIds":[15,16]}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROJECT_003"));
    }

    @Test
    @DisplayName("GET /{projectId}/members 는 200 과 역할·프로필이 포함된 멤버 목록을 반환한다")
    void 멤버_목록_조회_200() throws Exception {
        when(projectMemberQueryService.getMembers(eq(1L), any())).thenReturn(List.of(
                new ProjectMemberSummary(1L, "ssafy@ssafy.com", "secome",
                        "https://example.com/profiles/1.jpg", ProjectRole.LEADER, true),
                new ProjectMemberSummary(2L, "team_member@ssafy.com", "ssecome",
                        "https://example.com/profiles/2.jpg", ProjectRole.MEMBER, false)
        ));

        mockMvc.perform(get("/projects/1/members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].memberId").value(1))
                .andExpect(jsonPath("$[0].email").value("ssafy@ssafy.com"))
                .andExpect(jsonPath("$[0].name").value("secome"))
                .andExpect(jsonPath("$[0].profileImageUrl").value("https://example.com/profiles/1.jpg"))
                .andExpect(jsonPath("$[0].role").value("LEADER"))
                .andExpect(jsonPath("$[0].online").value(true))
                .andExpect(jsonPath("$[1].role").value("MEMBER"))
                .andExpect(jsonPath("$[1].online").value(false));
    }

    @Test
    @DisplayName("GET /{projectId}/members 는 존재하지 않는 프로젝트면 404 COMMON_004")
    void 멤버_목록_조회_프로젝트_없음_404() throws Exception {
        when(projectMemberQueryService.getMembers(eq(999L), any()))
                .thenThrow(new NotFoundException("존재하지 않는 프로젝트입니다: 999"));

        mockMvc.perform(get("/projects/999/members"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COMMON_004"));
    }

    @Test
    @DisplayName("GET /{projectId}/members 는 요청자가 이 프로젝트의 멤버가 아니면 403 PROJECT_006")
    void 멤버_목록_조회_멤버_아님_403() throws Exception {
        when(projectMemberQueryService.getMembers(eq(1L), any()))
                .thenThrow(new com.ssafy.secome.project.application.NotProjectMemberException(99L));

        mockMvc.perform(get("/projects/1/members"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_006"));
    }

    @Test
    @DisplayName("DELETE /{projectId}/members/{memberId} 는 204 를 반환한다")
    void 멤버_제거_204() throws Exception {
        mockMvc.perform(delete("/projects/1/members/15"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /{projectId}/members/{memberId} 는 요청자가 리더가 아니면 403 PROJECT_001")
    void 멤버_제거_리더_아님_403() throws Exception {
        doThrow(new NotProjectLeaderException(1L)).when(projectMemberService).removeMember(any());

        mockMvc.perform(delete("/projects/1/members/15"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_001"));
    }

    @Test
    @DisplayName("DELETE /{projectId}/members/{memberId} 는 대상이 멤버가 아니면 404 PROJECT_004")
    void 멤버_제거_대상_없음_404() throws Exception {
        doThrow(new ProjectMemberNotFoundException(15L)).when(projectMemberService).removeMember(any());

        mockMvc.perform(delete("/projects/1/members/15"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_004"));
    }

    @Test
    @DisplayName("DELETE /{projectId}/members/{memberId} 는 대상이 리더면 409 PROJECT_005")
    void 멤버_제거_리더_대상_409() throws Exception {
        doThrow(new CannotRemoveLeaderException(15L)).when(projectMemberService).removeMember(any());

        mockMvc.perform(delete("/projects/1/members/15"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROJECT_005"));
    }

    @Test
    @DisplayName("GET /{projectId}/invite-code 는 200 과 현재 초대 코드를 반환한다")
    void 초대코드_조회_200() throws Exception {
        when(projectInviteCodeService.getInviteCode(eq(1L), any())).thenReturn("AB3D9F2K");

        mockMvc.perform(get("/projects/1/invite-code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inviteCode").value("AB3D9F2K"));
    }

    @Test
    @DisplayName("GET /{projectId}/invite-code 는 미발급이면 200 과 inviteCode: null 을 반환한다")
    void 초대코드_조회_미발급_200() throws Exception {
        when(projectInviteCodeService.getInviteCode(eq(1L), any())).thenReturn(null);

        mockMvc.perform(get("/projects/1/invite-code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inviteCode").value(nullValue()));
    }

    @Test
    @DisplayName("GET /{projectId}/invite-code 는 요청자가 이 프로젝트의 멤버가 아니면 403 PROJECT_006")
    void 초대코드_조회_멤버_아님_403() throws Exception {
        when(projectInviteCodeService.getInviteCode(eq(1L), any()))
                .thenThrow(new com.ssafy.secome.project.application.NotProjectMemberException(1L));

        mockMvc.perform(get("/projects/1/invite-code"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_006"));
    }

    @Test
    @DisplayName("GET /{projectId}/invite-code 는 존재하지 않는 프로젝트면 404 PROJECT_007")
    void 초대코드_조회_없음_404() throws Exception {
        when(projectInviteCodeService.getInviteCode(eq(999L), any()))
                .thenThrow(new ProjectNotFoundException(999L));

        mockMvc.perform(get("/projects/999/invite-code"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    @Test
    @DisplayName("POST /{projectId}/invite-code 는 200 과 새로 발급된 코드를 반환한다")
    void 초대코드_발급_200() throws Exception {
        when(projectInviteCodeService.issueInviteCode(eq(1L), any())).thenReturn("AB3D9F2K");

        mockMvc.perform(post("/projects/1/invite-code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inviteCode").value("AB3D9F2K"));
    }

    @Test
    @DisplayName("POST /{projectId}/invite-code 는 요청자가 리더가 아니면 403 PROJECT_001")
    void 초대코드_발급_리더_아님_403() throws Exception {
        when(projectInviteCodeService.issueInviteCode(eq(1L), any()))
                .thenThrow(new NotProjectLeaderException(1L));

        mockMvc.perform(post("/projects/1/invite-code"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_001"));
    }

    @Test
    @DisplayName("POST /{projectId}/invite-code 는 존재하지 않는 프로젝트면 404 PROJECT_007")
    void 초대코드_발급_없음_404() throws Exception {
        when(projectInviteCodeService.issueInviteCode(eq(999L), any()))
                .thenThrow(new ProjectNotFoundException(999L));

        mockMvc.perform(post("/projects/999/invite-code"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    @Test
    @DisplayName("POST /join 은 201 과 합류한 멤버 정보를 반환한다")
    void 합류_201() throws Exception {
        when(projectInviteCodeService.joinByInviteCode(any())).thenReturn(ProjectMember.member(1L, 20L));
        when(memberQueryService.getMember(20L))
                .thenReturn(new MemberResult(20L, "join@test.com", "합류자", null, Instant.now()));

        mockMvc.perform(post("/projects/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\": \"AB3D9F2K\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.memberId").value(20))
                .andExpect(jsonPath("$.name").value("합류자"))
                .andExpect(jsonPath("$.role").value("MEMBER"));
    }

    @Test
    @DisplayName("POST /join 은 유효하지 않은 초대 코드면 404 PROJECT_008")
    void 합류_무효_코드_404() throws Exception {
        when(projectInviteCodeService.joinByInviteCode(any()))
                .thenThrow(new InvalidInviteCodeException("ZZ999999"));

        mockMvc.perform(post("/projects/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\": \"ZZ999999\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_008"));
    }

    @Test
    @DisplayName("POST /join 은 이미 멤버면 409 PROJECT_002")
    void 합류_이미_멤버_409() throws Exception {
        when(projectInviteCodeService.joinByInviteCode(any()))
                .thenThrow(new DuplicateProjectMemberException(20L));

        mockMvc.perform(post("/projects/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\": \"AB3D9F2K\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROJECT_002"));
    }

    @Test
    @DisplayName("POST /join 은 정원이 다 찼으면 409 PROJECT_003")
    void 합류_정원_초과_409() throws Exception {
        when(projectInviteCodeService.joinByInviteCode(any()))
                .thenThrow(new ProjectMemberLimitExceededException(1L));

        mockMvc.perform(post("/projects/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\": \"AB3D9F2K\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROJECT_003"));
    }

    @Test
    @DisplayName("POST /join 은 초대 코드가 비어 있으면 400 COMMON_001")
    void 합류_코드_누락_400() throws Exception {
        mockMvc.perform(post("/projects/join")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"inviteCode\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("DELETE /{projectId} 는 204 를 반환한다")
    void 프로젝트_삭제_204() throws Exception {
        mockMvc.perform(delete("/projects/1"))
                .andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("DELETE /{projectId} 는 요청자가 리더가 아니면 403 PROJECT_001")
    void 프로젝트_삭제_리더_아님_403() throws Exception {
        doThrow(new NotProjectLeaderException(1L)).when(projectDeletionService).deleteProject(any(), any());

        mockMvc.perform(delete("/projects/1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_001"));
    }

    @Test
    @DisplayName("DELETE /{projectId} 는 존재하지 않는 프로젝트면 404 PROJECT_007")
    void 프로젝트_삭제_없음_404() throws Exception {
        doThrow(new ProjectNotFoundException(999L)).when(projectDeletionService).deleteProject(any(), any());

        mockMvc.perform(delete("/projects/999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    private static final String APPEND_URL = "/projects/1/interview-answers";

    private org.springframework.test.web.servlet.ResultActions 문답_추가(String body) throws Exception {
        return mockMvc.perform(post(APPEND_URL).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @DisplayName("문답 추가는 201 과 누적 개수를 반환한다")
    void 문답_추가_201() throws Exception {
        when(projectInterviewAppendService.appendAnswers(eq(1L), any(), any())).thenReturn(12);

        문답_추가("""
                {"interviewAnswers":[{"questionText":"타깃 사용자는?","answerText":"사내 협업 팀"}]}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalCount").value(12));
    }

    @Test
    @DisplayName("문답 추가는 answerText 가 null 이어도 201 - 건너뜀 표시라 검증 실패가 아니다")
    void 문답_추가_건너뜀_201() throws Exception {
        when(projectInterviewAppendService.appendAnswers(any(), any(), any())).thenReturn(11);

        문답_추가("""
                {"interviewAnswers":[{"questionText":"타깃 사용자는?","answerText":null}]}
                """)
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("문답 추가는 원소가 null 이면 400 - 500 이 아니다")
    void 문답_추가_null_원소_400() throws Exception {
        // 컨테이너 원소 cascade 가 없으면 [null] 이 통과해 변환에서 NPE(500)가 된다
        문답_추가("""
                {"interviewAnswers":[null]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        verify(projectInterviewAppendService, org.mockito.Mockito.never())
                .appendAnswers(any(), any(), any());
    }

    @Test
    @DisplayName("문답 추가는 questionText 가 비면 400")
    void 문답_추가_질문_공백_400() throws Exception {
        문답_추가("""
                {"interviewAnswers":[{"questionText":"  ","answerText":"답"}]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("문답 추가는 빈 배열이면 400")
    void 문답_추가_빈_배열_400() throws Exception {
        문답_추가("""
                {"interviewAnswers":[]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("문답 추가는 한 번에 30건을 넘으면 400 - 형식 상한은 요청 검증이, 누적 상한은 409 가 막는다")
    void 문답_추가_원소_초과_400() throws Exception {
        String answers = java.util.stream.IntStream.rangeClosed(1, 31)
                .mapToObj(i -> "{\"questionText\":\"질문 " + i + "\",\"answerText\":\"답\"}")
                .collect(java.util.stream.Collectors.joining(","));

        문답_추가("""
                {"interviewAnswers":[%s]}
                """.formatted(answers))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        verify(projectInterviewAppendService, org.mockito.Mockito.never())
                .appendAnswers(any(), any(), any());
    }

    @Test
    @DisplayName("문답 추가는 누적 상한을 넘으면 409 PROJECT_011")
    void 문답_추가_상한_초과_409() throws Exception {
        when(projectInterviewAppendService.appendAnswers(any(), any(), any()))
                .thenThrow(new InterviewAnswerLimitExceededException(1L, 29, 2));

        문답_추가("""
                {"interviewAnswers":[{"questionText":"Q","answerText":"A"}]}
                """)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PROJECT_011"));
    }

    @Test
    @DisplayName("문답 추가는 리더가 아니면 403 PROJECT_001")
    void 문답_추가_리더_아님_403() throws Exception {
        when(projectInterviewAppendService.appendAnswers(any(), any(), any()))
                .thenThrow(new NotProjectLeaderException(99L));

        문답_추가("""
                {"interviewAnswers":[{"questionText":"Q","answerText":"A"}]}
                """)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PROJECT_001"));
    }

    @Test
    @DisplayName("문답 추가는 없는 프로젝트면 404 PROJECT_007")
    void 문답_추가_프로젝트_없음_404() throws Exception {
        when(projectInterviewAppendService.appendAnswers(any(), any(), any()))
                .thenThrow(new ProjectNotFoundException(1L));

        문답_추가("""
                {"interviewAnswers":[{"questionText":"Q","answerText":"A"}]}
                """)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }
}
