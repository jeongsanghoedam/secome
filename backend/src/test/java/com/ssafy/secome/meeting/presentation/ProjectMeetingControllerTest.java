package com.ssafy.secome.meeting.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.MeetingService;
import com.ssafy.secome.meeting.application.MeetingSummary;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProjectMeetingController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProjectMeetingControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MeetingService meetingService;

    @Test
    @DisplayName("프로젝트의 회의 요약 목록을 반환한다")
    void 프로젝트_회의_목록_200() throws Exception {
        when(meetingService.list(eq(1L), any())).thenReturn(List.of(
                new MeetingSummary(10L, "킥오프", Instant.parse("2026-07-21T14:00:00Z"), null,
                        35, "호스트김", 2, List.of("주제1", "주제2"))));

        mockMvc.perform(get("/projects/1/meetings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("킥오프"))
                .andExpect(jsonPath("$[0].totalDurationMinutes").value(35))
                .andExpect(jsonPath("$[0].hostName").value("호스트김"))
                .andExpect(jsonPath("$[0].participantCount").value(2))
                .andExpect(jsonPath("$[0].topics[0]").value("주제1"));
    }

    @Test
    @DisplayName("종료된 회의 목록을 종료 시각과 함께 반환한다")
    void 종료_회의_목록_200() throws Exception {
        when(meetingService.listEnded(eq(1L), any())).thenReturn(List.of(
                new MeetingSummary(10L, "킥오프", Instant.parse("2026-07-21T14:00:00Z"),
                        Instant.parse("2026-07-21T15:00:00Z"), 35, "호스트김", 2, List.of("주제1"))));

        mockMvc.perform(get("/projects/1/meetings/ended"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("킥오프"))
                .andExpect(jsonPath("$[0].endedAt").value("2026-07-21T15:00:00Z"));
    }
}
