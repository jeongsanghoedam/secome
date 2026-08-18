package com.ssafy.secome.project.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.project.domain.Project;
import com.ssafy.secome.project.domain.ProjectMember;
import com.ssafy.secome.project.domain.ProjectMemberRepository;
import com.ssafy.secome.project.domain.ProjectRepository;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class ProjectInviteCodeServiceTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private ProjectMemberRepository projectMemberRepository;

    @Mock
    private ProjectMemberService projectMemberService;

    private ProjectInviteCodeService service;

    @BeforeEach
    void setUp() {
        service = spy(new ProjectInviteCodeService(projectRepository, projectMemberRepository, projectMemberService));
    }

    // DB가 채번하는 id를 흉내낸다 — 합류는 project.getId()로 멤버를 조회·저장하기 때문
    private Project projectWithInviteCode(Long projectId, String inviteCode) {
        Project project = Project.create(1L, "프로젝트", "설명");
        project.issueInviteCode(inviteCode);
        ReflectionTestUtils.setField(project, "id", projectId);
        return project;
    }

    @Test
    @DisplayName("generateCode()는 8자리이고 헷갈리는 문자(0/O/1/I/L)를 포함하지 않는다")
    void 코드_생성_형식() {
        String code = service.generateCode();

        assertThat(code).hasSize(8);
        assertThat(code).matches("[A-HJKMNP-Z2-9]{8}");
    }

    @Test
    @DisplayName("generateCode()는 매번 다른 코드를 생성한다")
    void 코드_생성_랜덤성() {
        Set<String> codes = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            codes.add(service.generateCode());
        }

        assertThat(codes).hasSize(100);
    }

    @Test
    @DisplayName("리더가 조회하면 저장된 초대 코드를 반환한다")
    void 조회_성공() {
        Project project = Project.create(1L, "프로젝트", "설명");
        project.issueInviteCode("AB3D9F2K");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));

        String result = service.getInviteCode(1L, 10L);

        assertThat(result).isEqualTo("AB3D9F2K");
    }

    @Test
    @DisplayName("아직 발급된 적 없으면 null을 반환한다")
    void 조회_미발급() {
        Project project = Project.create(1L, "프로젝트", "설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));

        String result = service.getInviteCode(1L, 10L);

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("조회 시 존재하지 않는 프로젝트면 ProjectNotFoundException")
    void 조회_프로젝트_없음() {
        given(projectRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.getInviteCode(999L, 10L))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(projectMemberService, never()).requireMember(any(), any());
    }

    @Test
    @DisplayName("조회 시 요청자가 이 프로젝트의 멤버가 아니면 NotProjectMemberException")
    void 조회_멤버_아님() {
        Project project = Project.create(1L, "프로젝트", "설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        willThrow(new NotProjectMemberException(20L)).given(projectMemberService).requireMember(1L, 20L);

        assertThatThrownBy(() -> service.getInviteCode(1L, 20L))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("유효한 코드로 합류하면 멤버로 등록된다")
    void 합류_성공() {
        Project project = projectWithInviteCode(1L, "AB3D9F2K");
        ProjectMember joined = ProjectMember.member(1L, 20L);
        given(projectRepository.findByInviteCode("AB3D9F2K")).willReturn(Optional.of(project));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 20L)).willReturn(false);
        given(projectMemberRepository.countByProjectId(1L)).willReturn(4L);
        given(projectMemberService.registerMember(1L, 20L)).willReturn(joined);

        ProjectMember result = service.joinByInviteCode(new JoinProjectCommand("AB3D9F2K", 20L));

        assertThat(result).isSameAs(joined);
    }

    @Test
    @DisplayName("그런 초대 코드를 가진 프로젝트가 없으면 InvalidInviteCodeException")
    void 합류_무효_코드() {
        given(projectRepository.findByInviteCode("ZZ999999")).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.joinByInviteCode(new JoinProjectCommand("ZZ999999", 20L)))
                .isInstanceOf(InvalidInviteCodeException.class);

        verify(projectMemberService, never()).registerMember(any(), any());
    }

    @Test
    @DisplayName("이미 이 프로젝트의 멤버면 DuplicateProjectMemberException")
    void 합류_이미_멤버() {
        Project project = projectWithInviteCode(1L, "AB3D9F2K");
        given(projectRepository.findByInviteCode("AB3D9F2K")).willReturn(Optional.of(project));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 20L)).willReturn(true);

        assertThatThrownBy(() -> service.joinByInviteCode(new JoinProjectCommand("AB3D9F2K", 20L)))
                .isInstanceOf(DuplicateProjectMemberException.class);

        verify(projectMemberService, never()).registerMember(any(), any());
    }

    @Test
    @DisplayName("정원이 다 찼으면 ProjectMemberLimitExceededException")
    void 합류_정원_초과() {
        Project project = projectWithInviteCode(1L, "AB3D9F2K");
        given(projectRepository.findByInviteCode("AB3D9F2K")).willReturn(Optional.of(project));
        given(projectMemberRepository.existsByProjectIdAndMemberId(1L, 20L)).willReturn(false);
        given(projectMemberRepository.countByProjectId(1L)).willReturn((long) ProjectMemberService.MAX_MEMBER_COUNT);

        assertThatThrownBy(() -> service.joinByInviteCode(new JoinProjectCommand("AB3D9F2K", 20L)))
                .isInstanceOf(ProjectMemberLimitExceededException.class);

        verify(projectMemberService, never()).registerMember(any(), any());
    }

    @Test
    @DisplayName("리더가 발급하면 생성된 코드가 프로젝트에 저장된다")
    void 발급_성공() {
        Project project = Project.create(1L, "프로젝트", "설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        doReturn("AB3D9F2K").when(service).generateCode();
        given(projectRepository.existsByInviteCode("AB3D9F2K")).willReturn(false);

        String result = service.issueInviteCode(1L, 10L);

        assertThat(result).isEqualTo("AB3D9F2K");
        assertThat(project.getInviteCode()).isEqualTo("AB3D9F2K");
    }

    @Test
    @DisplayName("이미 있는 코드와 충돌하면 재시도해서 다른 코드를 쓴다")
    void 발급_충돌시_재시도() {
        Project project = Project.create(1L, "프로젝트", "설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        doReturn("DUP00000", "OK234567").when(service).generateCode();
        given(projectRepository.existsByInviteCode("DUP00000")).willReturn(true);
        given(projectRepository.existsByInviteCode("OK234567")).willReturn(false);

        String result = service.issueInviteCode(1L, 10L);

        assertThat(result).isEqualTo("OK234567");
    }

    @Test
    @DisplayName("재시도 상한을 넘기면 IllegalStateException")
    void 발급_재시도_상한_초과() {
        Project project = Project.create(1L, "프로젝트", "설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        doReturn("DUP00000").when(service).generateCode();
        given(projectRepository.existsByInviteCode("DUP00000")).willReturn(true);

        assertThatThrownBy(() -> service.issueInviteCode(1L, 10L))
                .isInstanceOf(IllegalStateException.class);

        verify(projectRepository, times(5)).existsByInviteCode("DUP00000");
    }

    @Test
    @DisplayName("존재하지 않는 프로젝트면 ProjectNotFoundException")
    void 발급_프로젝트_없음() {
        given(projectRepository.findById(999L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> service.issueInviteCode(999L, 10L))
                .isInstanceOf(ProjectNotFoundException.class);

        verify(projectMemberService, never()).requireLeader(any(), any());
    }

    @Test
    @DisplayName("요청자가 리더가 아니면 NotProjectLeaderException")
    void 발급_리더_아님() {
        Project project = Project.create(1L, "프로젝트", "설명");
        given(projectRepository.findById(1L)).willReturn(Optional.of(project));
        willThrow(new NotProjectLeaderException(20L)).given(projectMemberService).requireLeader(1L, 20L);

        assertThatThrownBy(() -> service.issueInviteCode(1L, 20L))
                .isInstanceOf(NotProjectLeaderException.class);
    }
}
