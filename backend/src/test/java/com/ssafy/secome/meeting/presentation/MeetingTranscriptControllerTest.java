package com.ssafy.secome.meeting.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.MeetingTranscriptResult;
import com.ssafy.secome.meeting.application.MeetingTranscriptService;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.meeting.application.SessionNotInMeetingException;
import com.ssafy.secome.meeting.application.TranscriptCursorNotFoundException;
import com.ssafy.secome.meeting.domain.MeetingTranscriptStatus;
import com.ssafy.secome.meeting.domain.MeetingUtterance;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MeetingTranscriptController.class)
@AutoConfigureMockMvc(addFilters = false)
class MeetingTranscriptControllerTest {

    private static final Instant BASE = Instant.parse("2026-07-31T01:00:00Z");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MeetingTranscriptService meetingTranscriptService;

    private MeetingTranscriptResult 한_페이지(MeetingTranscriptStatus status) {
        return new MeetingTranscriptResult(
                status,
                List.of(new MeetingUtterance(1001L, 7L, BASE, BASE.plusSeconds(4), "이번 스프린트 범위부터 정리하시죠.")),
                1001L,
                true);
    }

    @Test
    @DisplayName("발언과 상태, 다음 커서를 함께 준다")
    void 조회() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), any(), any(), eq(100)))
                .thenReturn(한_페이지(MeetingTranscriptStatus.READY));

        mockMvc.perform(get("/meetings/10/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"))
                .andExpect(jsonPath("$.utterances[0].utteranceId").value(1001))
                .andExpect(jsonPath("$.utterances[0].agendaItemId").value(7))
                .andExpect(jsonPath("$.utterances[0].text").value("이번 스프린트 범위부터 정리하시죠."))
                .andExpect(jsonPath("$.utterances[0].startedAt").value("2026-07-31T01:00:00Z"))
                .andExpect(jsonPath("$.utterances[0].endedAt").value("2026-07-31T01:00:04Z"))
                .andExpect(jsonPath("$.nextCursor").value(1001))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    @DisplayName("발언자는 내려주지 않는다 — 방 전체를 섞어 녹음하므로 알 수 없다")
    void 발언자_없음() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), any(), any(), eq(100)))
                .thenReturn(한_페이지(MeetingTranscriptStatus.READY));

        mockMvc.perform(get("/meetings/10/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.utterances[0].speakerId").doesNotExist());
    }

    @Test
    @DisplayName("일부 세션을 잃었으면 PARTIAL 로 알린다")
    void 일부_손실() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), any(), any(), eq(100)))
                .thenReturn(한_페이지(MeetingTranscriptStatus.PARTIAL));

        mockMvc.perform(get("/meetings/10/transcript"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("PARTIAL"));
    }

    @Test
    @DisplayName("안건·커서·size 를 그대로 넘긴다")
    void 조회_조건_전달() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), eq(7L), eq(1001L), eq(50)))
                .thenReturn(한_페이지(MeetingTranscriptStatus.READY));

        mockMvc.perform(get("/meetings/10/transcript")
                        .param("agendaItemId", "7")
                        .param("cursor", "1001")
                        .param("size", "50"))
                .andExpect(status().isOk());

        verify(meetingTranscriptService).read(eq(10L), any(), eq(7L), eq(1001L), eq(50));
    }

    @Test
    @DisplayName("size 를 안 주면 100건을 요청한다")
    void size_기본값() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), any(), any(), eq(100)))
                .thenReturn(한_페이지(MeetingTranscriptStatus.READY));

        mockMvc.perform(get("/meetings/10/transcript")).andExpect(status().isOk());

        verify(meetingTranscriptService).read(eq(10L), any(), isNull(), isNull(), eq(100));
    }

    @Test
    @DisplayName("회의가 없으면 404 MEETING_001")
    void 회의없음_404() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), any(), any(), anyInt()))
                .thenThrow(new MeetingNotFoundException());

        mockMvc.perform(get("/meetings/10/transcript"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("다른 회의의 안건이면 400 MEETING_002")
    void 남의_안건_400() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), eq(99L), any(), anyInt()))
                .thenThrow(new SessionNotInMeetingException(99L, 10L));

        mockMvc.perform(get("/meetings/10/transcript").param("agendaItemId", "99"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("MEETING_002"));
    }

    @Test
    @DisplayName("프로젝트 팀원이 아니면 403 MEETING_004")
    void 권한없음_403() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), any(), any(), anyInt()))
                .thenThrow(new NotProjectMemberException(99L));

        mockMvc.perform(get("/meetings/10/transcript"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }

    @Test
    @DisplayName("커서가 가리키는 발화가 사라졌으면 400 COMMON_001")
    void 사라진_커서_400() throws Exception {
        when(meetingTranscriptService.read(eq(10L), any(), any(), eq(42L), anyInt()))
                .thenThrow(new TranscriptCursorNotFoundException(42L));

        mockMvc.perform(get("/meetings/10/transcript").param("cursor", "42"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }
}
