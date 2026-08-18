package com.ssafy.secome.meeting.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.application.NotHostException;
import com.ssafy.secome.meeting.application.NotMeetingParticipantException;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.application.SessionEndService;
import com.ssafy.secome.meeting.application.SessionNotFoundException;
import com.ssafy.secome.meeting.application.SessionOutOfOrderException;
import com.ssafy.secome.meeting.application.SessionPlanResult;
import com.ssafy.secome.meeting.application.SessionProgressResult;
import com.ssafy.secome.meeting.application.SessionResult;
import com.ssafy.secome.meeting.application.SessionService;
import com.ssafy.secome.meeting.application.SessionStartService;
import com.ssafy.secome.meeting.domain.SessionNotModifiableException;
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

@WebMvcTest(SessionController.class)
@AutoConfigureMockMvc(addFilters = false)
class SessionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SessionService sessionService;

    @MockitoBean
    private SessionStartService sessionStartService;

    @MockitoBean
    private SessionEndService sessionEndService;

    private static final String VALID_BODY = """
            {
              "sessions": [
                {"topic": "주제A", "durationMinutes": 20, "goals": ["목표1"]}
              ]
            }
            """;

    private static final Instant START_AT = Instant.parse("2026-07-21T00:00:00Z");

    private SessionPlanResult plan() {
        return SessionPlanResult.of(START_AT,
                List.of(com.ssafy.secome.meeting.domain.Session.create(10L, "주제A", 20, List.of("목표1"))));
    }

    @Test
    @DisplayName("PUT 정상이면 200 과 세션 계획을 반환한다")
    void 교체_200() throws Exception {
        when(sessionService.replace(any())).thenReturn(plan());

        mockMvc.perform(put("/meetings/10/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.endAt").value("2026-07-21T00:20:00Z"))
                .andExpect(jsonPath("$.sessions[0].topic").value("주제A"))
                .andExpect(jsonPath("$.sessions[0].durationMinutes").value(20));
    }

    @Test
    @DisplayName("PUT 세션이 비면 400 COMMON_001")
    void 교체_빈세션_400() throws Exception {
        mockMvc.perform(put("/meetings/10/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sessions\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("PUT 참가자가 아니면 403 MEETING_005")
    void 교체_권한없음_403() throws Exception {
        when(sessionService.replace(any())).thenThrow(new NotMeetingParticipantException(99L));

        mockMvc.perform(put("/meetings/10/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_005"));
    }

    @Test
    @DisplayName("GET 이면 200 과 세션 계획을 반환한다")
    void 조회_200() throws Exception {
        when(sessionService.getSessions(eq(10L), any())).thenReturn(plan());

        mockMvc.perform(get("/meetings/10/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessions[0].topic").value("주제A"));
    }

    @Test
    @DisplayName("GET 준비가 없으면 200 과 빈 세션 배열")
    void 조회_빈결과_200() throws Exception {
        when(sessionService.getSessions(eq(10L), any()))
                .thenReturn(SessionPlanResult.of(START_AT, List.of()));

        mockMvc.perform(get("/meetings/10/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessions").isEmpty());
    }

    @Test
    @DisplayName("GET 회의가 없으면 404 COMMON_004")
    void 조회_회의없음_404() throws Exception {
        when(sessionService.getSessions(eq(10L), any()))
                .thenThrow(new NotFoundException("존재하지 않는 회의"));

        mockMvc.perform(get("/meetings/10/sessions"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COMMON_004"));
    }

    @Test
    @DisplayName("GET progress 진행 중이면 200 과 현재·다음 세션을 반환한다")
    void 진행상태_200() throws Exception {
        when(sessionService.getProgress(eq(10L), any())).thenReturn(new SessionProgressResult(
                START_AT, 2, 1, 2, sessionResult("IN_PROGRESS"), sessionResult("NOT_STARTED")));

        mockMvc.perform(get("/meetings/10/sessions/progress"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current.topic").value("주제A"))
                .andExpect(jsonPath("$.currentOrder").value(1))
                .andExpect(jsonPath("$.nextOrder").value(2))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.serverNow").exists());
    }

    @Test
    @DisplayName("GET progress 진행 중인 세션이 없어도 404 가 아니라 200 이다")
    void 진행상태_현재없음_200() throws Exception {
        when(sessionService.getProgress(eq(10L), any()))
                .thenReturn(new SessionProgressResult(START_AT, 2, null, 1, null, sessionResult("NOT_STARTED")));

        mockMvc.perform(get("/meetings/10/sessions/progress"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.current").doesNotExist())
                .andExpect(jsonPath("$.currentOrder").doesNotExist())
                .andExpect(jsonPath("$.nextOrder").value(1))
                .andExpect(jsonPath("$.next.topic").value("주제A"));
    }

    @Test
    @DisplayName("GET progress 프로젝트 멤버가 아니면 403 MEETING_004")
    void 진행상태_권한없음_403() throws Exception {
        when(sessionService.getProgress(eq(10L), any()))
                .thenThrow(new NotProjectMemberException(99L));

        mockMvc.perform(get("/meetings/10/sessions/progress"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }

    private SessionResult sessionResult(String status) {
        return new SessionResult(1L, "주제A", 20, List.of("목표1"), status, null, null);
    }

    @Test
    @DisplayName("POST start 정상이면 200과 세션을 반환한다")
    void 시작_200() throws Exception {
        when(sessionStartService.start(eq(10L), eq(1L), any())).thenReturn(sessionResult("IN_PROGRESS"));

        mockMvc.perform(post("/meetings/10/sessions/1/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    @DisplayName("POST start 호스트가 아니면 403 AUTH_005")
    void 시작_호스트아님_403() throws Exception {
        when(sessionStartService.start(eq(10L), eq(1L), any())).thenThrow(new NotHostException());

        mockMvc.perform(post("/meetings/10/sessions/1/start"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AUTH_005"));
    }

    @Test
    @DisplayName("POST start 순서 위반이면 409 MEETING_014")
    void 시작_순서위반_409() throws Exception {
        when(sessionStartService.start(eq(10L), eq(2L), any())).thenThrow(new SessionOutOfOrderException());

        mockMvc.perform(post("/meetings/10/sessions/2/start"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_014"));
    }

    @Test
    @DisplayName("POST start 세션이 없으면 404 MEETING_013")
    void 시작_세션없음_404() throws Exception {
        when(sessionStartService.start(eq(10L), eq(999L), any())).thenThrow(new SessionNotFoundException());

        mockMvc.perform(post("/meetings/10/sessions/999/start"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_013"));
    }

    @Test
    @DisplayName("POST end 정상이면 200과 세션을 반환한다")
    void 종료_200() throws Exception {
        when(sessionEndService.end(eq(10L), eq(1L), any())).thenReturn(sessionResult("ENDED"));

        mockMvc.perform(post("/meetings/10/sessions/1/end"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ENDED"));
    }

    @Test
    @DisplayName("POST end 상태가 유효하지 않으면 409 MEETING_015")
    void 종료_상태오류_409() throws Exception {
        when(sessionEndService.end(eq(10L), eq(1L), any())).thenThrow(new SessionNotModifiableException());

        mockMvc.perform(post("/meetings/10/sessions/1/end"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MEETING_015"));
    }

    // Result -> Response 매핑은 위치로 짜여 있어 필드를 바꿔 넣어도 컴파일된다. 값을 전부 다르게 줘서
    // 한 자리라도 어긋나면 걸리게 한다 — 특히 같은 타입인 startedAt·endedAt 이 그렇다.
    @Test
    @DisplayName("세션 응답은 Result 의 모든 필드를 그대로 옮긴다")
    void 세션_응답_매핑() throws Exception {
        when(sessionEndService.end(eq(10L), eq(1L), any())).thenReturn(new SessionResult(
                7L,
                "주제B",
                45,
                List.of("목표1", "목표2"),
                "ENDED",
                Instant.parse("2026-07-21T01:00:00Z"),
                Instant.parse("2026-07-21T01:45:00Z")));

        mockMvc.perform(post("/meetings/10/sessions/1/end"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.topic").value("주제B"))
                .andExpect(jsonPath("$.durationMinutes").value(45))
                .andExpect(jsonPath("$.goals.length()").value(2))
                .andExpect(jsonPath("$.goals[0]").value("목표1"))
                .andExpect(jsonPath("$.goals[1]").value("목표2"))
                .andExpect(jsonPath("$.status").value("ENDED"))
                .andExpect(jsonPath("$.startedAt").value("2026-07-21T01:00:00Z"))
                .andExpect(jsonPath("$.endedAt").value("2026-07-21T01:45:00Z"));
    }
}
