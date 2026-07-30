package com.ssafy.secome.meeting.presentation;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.nullable;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.CreateMeetingService;
import com.ssafy.secome.meeting.application.HostTransferResult;
import com.ssafy.secome.meeting.application.HostTransferService;
import com.ssafy.secome.meeting.application.MeetingDetailResult;
import com.ssafy.secome.meeting.application.MeetingDetailService;
import com.ssafy.secome.meeting.application.MeetingEndResult;
import com.ssafy.secome.meeting.application.MeetingEndService;
import com.ssafy.secome.meeting.application.MeetingFullException;
import com.ssafy.secome.meeting.application.MeetingJoinResult;
import com.ssafy.secome.meeting.application.MeetingJoinService;
import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.NotHostException;
import com.ssafy.secome.meeting.application.CancelMeetingService;
import com.ssafy.secome.meeting.application.MeetingCancelResult;
import com.ssafy.secome.meeting.domain.MeetingNotModifiableException;
import com.ssafy.secome.meeting.application.NotInvitedException;
import com.ssafy.secome.meeting.application.NotMeetingParticipantException;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.application.ParticipantNotFoundException;
import com.ssafy.secome.meeting.application.ConnectedMember;
import com.ssafy.secome.meeting.application.ConnectedMemberService;
import com.ssafy.secome.meeting.application.CreatedMeeting;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MeetingController.class)
@AutoConfigureMockMvc(addFilters = false)
class MeetingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private CreateMeetingService createMeetingService;

    @MockitoBean
    private MeetingJoinService meetingJoinService;

    @MockitoBean
    private MeetingEndService meetingEndService;

    @MockitoBean
    private ConnectedMemberService connectedMemberService;

    @MockitoBean
    private HostTransferService hostTransferService;

    @MockitoBean
    private CancelMeetingService cancelMeetingService;

    @MockitoBean
    private MeetingDetailService meetingDetailService;

    @Test
    @DisplayName("정상 요청이면 201 과 회의 정보(호스트/참가자)를 반환한다")
    void 정상_생성_201() throws Exception {
        CreatedMeeting created = new CreatedMeeting(
                10L, 1L, "킥오프", Instant.parse("2026-07-21T14:00:00Z"),
                List.of(
                        new CreatedMeeting.Participant(1L, ParticipantRole.HOST),
                        new CreatedMeeting.Participant(2L, ParticipantRole.PARTICIPANT)));
        when(createMeetingService.create(any())).thenReturn(created);

        String body = """
                {
                  "projectId": 1,
                  "title": "킥오프",
                  "startAt": "2026-07-21T14:00:00Z",
                  "participantMemberIds": [2]
                }
                """;

        mockMvc.perform(post("/meetings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participants[0].memberId").value(1))
                .andExpect(jsonPath("$.participants[0].role").value("HOST"))
                .andExpect(jsonPath("$.participants[1].memberId").value(2))
                .andExpect(jsonPath("$.participants[1].role").value("PARTICIPANT"));
    }

    @Test
    @DisplayName("제목이 비면 400 COMMON_001 로 응답한다")
    void 제목_누락_400() throws Exception {
        String body = """
                {
                  "projectId": 1,
                  "title": " ",
                  "startAt": "2026-07-21T14:00:00Z",
                  "participantMemberIds": [2]
                }
                """;

        mockMvc.perform(post("/meetings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("참가자 목록이 비면 400 COMMON_001 로 응답한다")
    void 참가자_누락_400() throws Exception {
        String body = """
                {
                  "projectId": 1,
                  "title": "킥오프",
                  "startAt": "2026-07-21T14:00:00Z",
                  "participantMemberIds": []
                }
                """;

        mockMvc.perform(post("/meetings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("정상 입장이면 200 과 livekitUrl/accessToken/role 을 반환한다")
    void 입장_200() throws Exception {
        MeetingJoinResult result = new MeetingJoinResult(
                1L, "wss://secome-test.livekit.cloud", "token-value", ParticipantRole.HOST);
        when(meetingJoinService.join(nullable(Long.class), nullable(Long.class))).thenReturn(result);

        mockMvc.perform(post("/meetings/1/join"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meetingId").value(1))
                .andExpect(jsonPath("$.livekitUrl").value("wss://secome-test.livekit.cloud"))
                .andExpect(jsonPath("$.accessToken").value("token-value"))
                .andExpect(jsonPath("$.role").value("HOST"));
    }

    @Test
    @DisplayName("초대 안 된 사용자는 403 MEETING_005 로 응답한다")
    void 입장_초대안됨_403() throws Exception {
        when(meetingJoinService.join(nullable(Long.class), nullable(Long.class))).thenThrow(new NotInvitedException());

        mockMvc.perform(post("/meetings/1/join"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_005"));
    }

    @Test
    @DisplayName("회의가 없으면 404 MEETING_001 로 응답한다")
    void 입장_회의없음_404() throws Exception {
        when(meetingJoinService.join(nullable(Long.class), nullable(Long.class))).thenThrow(new MeetingNotFoundException());

        mockMvc.perform(post("/meetings/1/join"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("정원이 초과되면 409 MEETING_006 으로 응답한다")
    void 입장_정원초과_409() throws Exception {
        when(meetingJoinService.join(nullable(Long.class), nullable(Long.class))).thenThrow(new MeetingFullException());

        mockMvc.perform(post("/meetings/1/join"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_006"));
    }

    @Test
    @DisplayName("정상 종료면 200 과 status=ENDED, endedAt 을 반환하고 경로의 meetingId 를 그대로 전달한다")
    void 종료_200() throws Exception {
        Instant endedAt = Instant.parse("2026-07-22T10:00:00Z");
        MeetingEndResult result = new MeetingEndResult(1L, endedAt);
        when(meetingEndService.end(eq(1L), nullable(Long.class))).thenReturn(result);

        mockMvc.perform(post("/meetings/1/end"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meetingId").value(1))
                .andExpect(jsonPath("$.status").value("ENDED"))
                .andExpect(jsonPath("$.endedAt").value("2026-07-22T10:00:00Z"));

        verify(meetingEndService).end(eq(1L), nullable(Long.class));
    }

    @Test
    @DisplayName("호출자가 호스트가 아니면 403 AUTH_005 로 응답한다")
    void 종료_호스트아님_403() throws Exception {
        when(meetingEndService.end(eq(1L), nullable(Long.class))).thenThrow(new NotHostException());

        mockMvc.perform(post("/meetings/1/end"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_005"));
    }

    @Test
    @DisplayName("회의가 없거나 이미 종료됐으면 404 MEETING_001 로 응답한다")
    void 종료_회의없음_404() throws Exception {
        when(meetingEndService.end(eq(1L), nullable(Long.class))).thenThrow(new MeetingNotFoundException());

        mockMvc.perform(post("/meetings/1/end"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("정상 취소면 200과 status=CANCELED, canceledAt을 반환하고 경로의 meetingId를 그대로 전달한다")
    void 취소_200() throws Exception {
        Instant canceledAt = Instant.parse("2026-07-23T09:00:00Z");
        MeetingCancelResult result = new MeetingCancelResult(1L, canceledAt);
        when(cancelMeetingService.cancel(eq(1L), nullable(Long.class))).thenReturn(result);

        mockMvc.perform(post("/meetings/1/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.meetingId").value(1))
                .andExpect(jsonPath("$.status").value("CANCELED"))
                .andExpect(jsonPath("$.canceledAt").value("2026-07-23T09:00:00Z"));

        verify(cancelMeetingService).cancel(eq(1L), nullable(Long.class));
    }

    @Test
    @DisplayName("호출자가 호스트가 아니면 403 AUTH_005로 응답한다")
    void 취소_호스트아님_403() throws Exception {
        when(cancelMeetingService.cancel(eq(1L), nullable(Long.class))).thenThrow(new NotHostException());

        mockMvc.perform(post("/meetings/1/cancel"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_005"));
    }

    @Test
    @DisplayName("회의가 없으면 404 MEETING_001로 응답한다")
    void 취소_회의없음_404() throws Exception {
        when(cancelMeetingService.cancel(eq(1L), nullable(Long.class))).thenThrow(new MeetingNotFoundException());

        mockMvc.perform(post("/meetings/1/cancel"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("이미 취소·종료된 회의면 409 MEETING_010으로 응답한다")
    void 취소_수정불가_409() throws Exception {
        when(cancelMeetingService.cancel(eq(1L), nullable(Long.class))).thenThrow(new MeetingNotModifiableException());

        mockMvc.perform(post("/meetings/1/cancel"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_010"));
    }

    @Test
    @DisplayName("정상 조회면 200과 참가자 목록을 반환한다")
    void 참가자_조회_200() throws Exception {
        ConnectedMember status = new ConnectedMember(
                101L, 5L, ParticipantRole.HOST, true, false, Instant.parse("2026-07-19T14:00:00Z"),
                "재은", "jaeeun@example.com", "https://img/5.png");
        when(connectedMemberService.list(eq(1L), nullable(Long.class))).thenReturn(List.of(status));

        mockMvc.perform(get("/meetings/1/connected-members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connectedMembers[0].participantId").value(101))
                .andExpect(jsonPath("$.connectedMembers[0].memberId").value(5))
                .andExpect(jsonPath("$.connectedMembers[0].role").value("HOST"))
                .andExpect(jsonPath("$.connectedMembers[0].micEnabled").value(true))
                .andExpect(jsonPath("$.connectedMembers[0].camEnabled").value(false))
                .andExpect(jsonPath("$.connectedMembers[0].connectedAt").value("2026-07-19T14:00:00Z"))
                .andExpect(jsonPath("$.connectedMembers[0].name").value("재은"))
                .andExpect(jsonPath("$.connectedMembers[0].email").value("jaeeun@example.com"))
                .andExpect(jsonPath("$.connectedMembers[0].profileUrl").value("https://img/5.png"));
    }

    @Test
    @DisplayName("프로필을 못 찾은 접속자는 name/email/profileUrl이 null로 응답된다")
    void 참가자_조회_프로필_없음_null() throws Exception {
        ConnectedMember status = new ConnectedMember(
                101L, 5L, ParticipantRole.HOST, true, false, Instant.parse("2026-07-19T14:00:00Z"),
                null, null, null);
        when(connectedMemberService.list(eq(1L), nullable(Long.class))).thenReturn(List.of(status));

        mockMvc.perform(get("/meetings/1/connected-members"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connectedMembers[0].name").doesNotExist())
                .andExpect(jsonPath("$.connectedMembers[0].email").doesNotExist())
                .andExpect(jsonPath("$.connectedMembers[0].profileUrl").doesNotExist());
    }

    @Test
    @DisplayName("호출자가 프로젝트 멤버가 아니면 403 MEETING_004로 응답한다")
    void 참가자_조회_프로젝트_멤버_아님_403() throws Exception {
        when(connectedMemberService.list(eq(1L), nullable(Long.class)))
                .thenThrow(new NotProjectMemberException(999L));

        mockMvc.perform(get("/meetings/1/connected-members"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }

    @Test
    @DisplayName("회의가 없으면 404 MEETING_001로 응답한다")
    void 참가자_조회_회의없음_404() throws Exception {
        when(connectedMemberService.list(eq(1L), nullable(Long.class)))
                .thenThrow(new MeetingNotFoundException());

        mockMvc.perform(get("/meetings/1/connected-members"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("정상 위임이면 200과 participantId/role을 반환한다")
    void 역할변경_200() throws Exception {
        HostTransferResult result = new HostTransferResult(102L, ParticipantRole.HOST);
        when(hostTransferService.transfer(eq(1L), nullable(Long.class), eq(102L))).thenReturn(result);

        mockMvc.perform(patch("/meetings/1/participants/102/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"role\": \"HOST\" }"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.participantId").value(102))
                .andExpect(jsonPath("$.role").value("HOST"));
    }

    @Test
    @DisplayName("role이 COHOST면 400 COMMON_001로 응답한다")
    void 역할변경_COHOST_400() throws Exception {
        mockMvc.perform(patch("/meetings/1/participants/102/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"role\": \"COHOST\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("role이 빈 문자열이면 400 COMMON_001로 응답한다")
    void 역할변경_빈문자열_400() throws Exception {
        mockMvc.perform(patch("/meetings/1/participants/102/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"role\": \"\" }"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("호출자가 호스트가 아니면 403 AUTH_005로 응답한다")
    void 역할변경_호스트아님_403() throws Exception {
        when(hostTransferService.transfer(eq(1L), nullable(Long.class), eq(102L)))
                .thenThrow(new NotHostException());

        mockMvc.perform(patch("/meetings/1/participants/102/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"role\": \"HOST\" }"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_005"));
    }

    @Test
    @DisplayName("대상 참가자를 찾을 수 없으면 404 MEETING_007로 응답한다")
    void 역할변경_대상없음_404() throws Exception {
        when(hostTransferService.transfer(eq(1L), nullable(Long.class), eq(102L)))
                .thenThrow(new ParticipantNotFoundException());

        mockMvc.perform(patch("/meetings/1/participants/102/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"role\": \"HOST\" }"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_007"));
    }

    @Test
    @DisplayName("회의가 없거나 이미 종료됐으면 404 MEETING_001로 응답한다")
    void 역할변경_회의없음_404() throws Exception {
        when(hostTransferService.transfer(eq(1L), nullable(Long.class), eq(102L)))
                .thenThrow(new MeetingNotFoundException());

        mockMvc.perform(patch("/meetings/1/participants/102/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"role\": \"HOST\" }"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("정상 조회면 200과 회의 상세 정보(상태/참가자)를 반환한다")
    void 상세_조회_200() throws Exception {
        MeetingDetailResult result = new MeetingDetailResult(
                1L, 10L, "킥오프", Instant.parse("2026-07-21T14:00:00Z"), "SCHEDULED", null,
                1L, "김균호",
                List.of(new MeetingDetailResult.Participant(1L, "김균호", ParticipantRole.HOST, "url1")));
        when(meetingDetailService.getDetail(eq(1L), nullable(Long.class))).thenReturn(result);

        mockMvc.perform(get("/meetings/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.projectId").value(10))
                .andExpect(jsonPath("$.title").value("킥오프"))
                .andExpect(jsonPath("$.startAt").value("2026-07-21T14:00:00Z"))
                .andExpect(jsonPath("$.status").value("SCHEDULED"))
                .andExpect(jsonPath("$.endedAt").value(nullValue()))
                .andExpect(jsonPath("$.hostId").value(1))
                .andExpect(jsonPath("$.hostName").value("김균호"))
                .andExpect(jsonPath("$.participants[0].memberId").value(1))
                .andExpect(jsonPath("$.participants[0].name").value("김균호"))
                .andExpect(jsonPath("$.participants[0].role").value("HOST"))
                .andExpect(jsonPath("$.participants[0].profileImageUrl").value("url1"));
    }

    @Test
    @DisplayName("회의가 없으면 404 MEETING_001로 응답한다")
    void 상세_조회_회의없음_404() throws Exception {
        when(meetingDetailService.getDetail(eq(1L), nullable(Long.class)))
                .thenThrow(new MeetingNotFoundException());

        mockMvc.perform(get("/meetings/1"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("요청자가 참가자가 아니면 403 MEETING_005로 응답한다")
    void 상세_조회_참가자아님_403() throws Exception {
        when(meetingDetailService.getDetail(eq(1L), nullable(Long.class)))
                .thenThrow(new NotMeetingParticipantException(999L));

        mockMvc.perform(get("/meetings/1"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_005"));
    }
}
