package com.ssafy.secome.meeting.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.NotMeetingParticipantException;
import com.ssafy.secome.meeting.application.SessionService;
import com.ssafy.secome.meeting.application.SessionView;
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

    @Test
    @DisplayName("PUT 정상이면 200 과 세션 목록을 반환한다")
    void 교체_200() throws Exception {
        when(sessionService.replace(any()))
                .thenReturn(List.of(new SessionView(1L, "주제A", 20, List.of("목표1"))));

        mockMvc.perform(put("/meetings/10/sessions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].topic").value("주제A"))
                .andExpect(jsonPath("$[0].durationMinutes").value(20));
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
    @DisplayName("GET 이면 200 과 세션 목록을 반환한다")
    void 조회_200() throws Exception {
        when(sessionService.getSessions(eq(10L), any()))
                .thenReturn(List.of(new SessionView(1L, "주제A", 20, List.of("목표1"))));

        mockMvc.perform(get("/meetings/10/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].topic").value("주제A"));
    }

    @Test
    @DisplayName("GET 준비가 없으면 200 과 빈 배열")
    void 조회_빈결과_200() throws Exception {
        when(sessionService.getSessions(eq(10L), any())).thenReturn(List.of());

        mockMvc.perform(get("/meetings/10/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
