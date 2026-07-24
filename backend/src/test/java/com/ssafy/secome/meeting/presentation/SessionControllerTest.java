package com.ssafy.secome.meeting.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.meeting.application.NotMeetingParticipantException;
import com.ssafy.secome.meeting.application.SessionPlanResult;
import com.ssafy.secome.meeting.application.SessionService;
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
}
