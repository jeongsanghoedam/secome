package com.ssafy.secome.meeting.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.CreateMeetingService;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.Session;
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

    @Test
    @DisplayName("정상 요청이면 201 과 회의 정보(호스트/참가자/endAt)를 반환한다")
    void 정상_생성_201() throws Exception {
        Meeting meeting = Meeting.create(1L, "킥오프",
                Instant.parse("2026-07-21T14:00:00Z"),
                List.of(Session.create("주제", 20, List.of("목표"))));
        meeting.addHost(1L);
        meeting.addParticipant(2L);
        when(createMeetingService.create(any())).thenReturn(meeting);

        String body = """
                {
                  "teamId": 1,
                  "title": "킥오프",
                  "startAt": "2026-07-21T14:00:00Z",
                  "participantMemberIds": [2],
                  "sessions": [
                    { "topic": "주제", "durationMinutes": 20, "goals": ["목표"] }
                  ]
                }
                """;

        mockMvc.perform(post("/meetings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.participants[0].memberId").value(1))
                .andExpect(jsonPath("$.participants[0].role").value("HOST"))
                .andExpect(jsonPath("$.participants[1].memberId").value(2))
                .andExpect(jsonPath("$.participants[1].role").value("PARTICIPANT"))
                .andExpect(jsonPath("$.endAt").value("2026-07-21T14:20:00Z"));
    }

    @Test
    @DisplayName("제목이 비면 400 COMMON_001 로 응답한다")
    void 제목_누락_400() throws Exception {
        String body = """
                {
                  "teamId": 1,
                  "title": " ",
                  "startAt": "2026-07-21T14:00:00Z",
                  "participantMemberIds": [2],
                  "sessions": [
                    { "topic": "주제", "durationMinutes": 20, "goals": ["목표"] }
                  ]
                }
                """;

        mockMvc.perform(post("/meetings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("세션이 비면 400 COMMON_001 로 응답한다")
    void 세션_누락_400() throws Exception {
        String body = """
                {
                  "teamId": 1,
                  "title": "킥오프",
                  "startAt": "2026-07-21T14:00:00Z",
                  "participantMemberIds": [2],
                  "sessions": []
                }
                """;

        mockMvc.perform(post("/meetings")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }
}
