package com.ssafy.secome.minutes.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.MeetingNotFoundException;
import com.ssafy.secome.meeting.application.NotProjectMemberException;
import com.ssafy.secome.minutes.application.MeetingMinutesAlreadyExistsException;
import com.ssafy.secome.minutes.application.MeetingMinutesConflictException;
import com.ssafy.secome.minutes.application.MeetingMinutesGenerationService;
import com.ssafy.secome.minutes.application.MeetingMinutesNotFoundException;
import com.ssafy.secome.minutes.application.MeetingMinutesResult;
import com.ssafy.secome.minutes.application.MeetingMinutesService;
import com.ssafy.secome.minutes.application.MeetingTranscriptEmptyException;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(MeetingMinutesController.class)
@AutoConfigureMockMvc(addFilters = false)
class MeetingMinutesControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MeetingMinutesService meetingMinutesService;

    @MockitoBean
    private MeetingMinutesGenerationService meetingMinutesGenerationService;

    private MeetingMinutesResult result() {
        return new MeetingMinutesResult(
                21L, 10L, "1차 회의록", "본문", 1L, Instant.parse("2026-07-16T17:00:00Z"));
    }

    @Test
    @DisplayName("GET 은 200 과 회의록을 반환한다")
    void 조회_200() throws Exception {
        when(meetingMinutesService.getMinutes(eq(10L), any())).thenReturn(result());

        mockMvc.perform(get("/meetings/10/minutes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutesId").value(21))
                .andExpect(jsonPath("$.title").value("1차 회의록"));
    }

    @Test
    @DisplayName("GET 은 프로젝트 멤버가 아니면 403 MEETING_004")
    void 조회_권한없음_403() throws Exception {
        when(meetingMinutesService.getMinutes(eq(10L), any()))
                .thenThrow(new NotProjectMemberException(99L));

        mockMvc.perform(get("/meetings/10/minutes"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }

    @Test
    @DisplayName("GET 은 회의록이 없으면 404 MINUTES_001")
    void 조회_없음_404() throws Exception {
        when(meetingMinutesService.getMinutes(eq(10L), any()))
                .thenThrow(new MeetingMinutesNotFoundException(10L));

        mockMvc.perform(get("/meetings/10/minutes"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MINUTES_001"));
    }

    @Test
    @DisplayName("PATCH 는 200 과 수정된 회의록을 반환한다")
    void 수정_200() throws Exception {
        when(meetingMinutesService.updateMinutes(any())).thenReturn(result());

        mockMvc.perform(patch("/meetings/10/minutes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"1차 회의록\", \"content\": \"본문\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("1차 회의록"));
    }

    @Test
    @DisplayName("PATCH 는 title이 비어 있으면 400 COMMON_001")
    void 수정_제목없음_400() throws Exception {
        mockMvc.perform(patch("/meetings/10/minutes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"\", \"content\": \"본문\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("PATCH 는 프로젝트 멤버가 아니면 403 MEETING_004")
    void 수정_권한없음_403() throws Exception {
        when(meetingMinutesService.updateMinutes(any()))
                .thenThrow(new NotProjectMemberException(99L));

        mockMvc.perform(patch("/meetings/10/minutes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"제목\", \"content\": \"본문\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }

    @Test
    @DisplayName("PATCH 는 회의록이 없으면 404 MINUTES_001")
    void 수정_없음_404() throws Exception {
        when(meetingMinutesService.updateMinutes(any()))
                .thenThrow(new MeetingMinutesNotFoundException(10L));

        mockMvc.perform(patch("/meetings/10/minutes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"제목\", \"content\": \"본문\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MINUTES_001"));
    }

    @Test
    @DisplayName("PATCH 는 낙관적 락 충돌이면 409 MINUTES_002")
    void 수정_충돌_409() throws Exception {
        when(meetingMinutesService.updateMinutes(any()))
                .thenThrow(new MeetingMinutesConflictException(10L));

        mockMvc.perform(patch("/meetings/10/minutes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"제목\", \"content\": \"본문\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MINUTES_002"));
    }

    @Test
    @DisplayName("POST 는 body 없이 201 과 생성된 회의록을 반환한다")
    void 생성_201() throws Exception {
        when(meetingMinutesGenerationService.generate(eq(10L), any())).thenReturn(result());

        mockMvc.perform(post("/meetings/10/minutes"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.title").value("1차 회의록"));
    }

    @Test
    @DisplayName("POST 는 이미 회의록이 있으면 409 MINUTES_003")
    void 생성_이미존재_409() throws Exception {
        when(meetingMinutesGenerationService.generate(any(), any()))
                .thenThrow(new MeetingMinutesAlreadyExistsException(10L));

        mockMvc.perform(post("/meetings/10/minutes"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MINUTES_003"));
    }

    @Test
    @DisplayName("POST 는 변환된 대화 기록이 없으면 409 MINUTES_004")
    void 생성_대화기록없음_409() throws Exception {
        when(meetingMinutesGenerationService.generate(any(), any()))
                .thenThrow(new MeetingTranscriptEmptyException(10L));

        mockMvc.perform(post("/meetings/10/minutes"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("MINUTES_004"));
    }

    @Test
    @DisplayName("POST 는 존재하지 않는 회의면 404 MEETING_001")
    void 생성_회의없음_404() throws Exception {
        when(meetingMinutesGenerationService.generate(any(), any()))
                .thenThrow(new MeetingNotFoundException());

        mockMvc.perform(post("/meetings/10/minutes"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MEETING_001"));
    }

    @Test
    @DisplayName("POST 는 프로젝트 멤버가 아니면 403 MEETING_004")
    void 생성_권한없음_403() throws Exception {
        when(meetingMinutesGenerationService.generate(any(), any()))
                .thenThrow(new NotProjectMemberException(99L));

        mockMvc.perform(post("/meetings/10/minutes"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }

    @Test
    @DisplayName("DELETE 는 정상이면 204 와 빈 본문을 반환한다")
    void 삭제_204() throws Exception {
        mockMvc.perform(delete("/meetings/10/minutes"))
                .andExpect(status().isNoContent());

        verify(meetingMinutesService).deleteMinutes(eq(10L), any());
    }

    @Test
    @DisplayName("DELETE 는 회의록이 없으면 404 MINUTES_001")
    void 삭제_회의록없음_404() throws Exception {
        doThrow(new MeetingMinutesNotFoundException(10L))
                .when(meetingMinutesService).deleteMinutes(any(), any());

        mockMvc.perform(delete("/meetings/10/minutes"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MINUTES_001"));
    }

    @Test
    @DisplayName("DELETE 는 프로젝트 멤버가 아니면 403 MEETING_004")
    void 삭제_권한없음_403() throws Exception {
        doThrow(new NotProjectMemberException(99L))
                .when(meetingMinutesService).deleteMinutes(any(), any());

        mockMvc.perform(delete("/meetings/10/minutes"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }

    @Test
    @DisplayName("복구는 200 과 되살린 회의록을 반환한다")
    void 복구_200() throws Exception {
        when(meetingMinutesService.restoreMinutes(eq(10L), any())).thenReturn(result());

        mockMvc.perform(patch("/meetings/10/minutes/restore"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.minutesId").value(21))
                .andExpect(jsonPath("$.title").value("1차 회의록"));
    }

    @Test
    @DisplayName("복구할 삭제된 회의록이 없으면 404 MINUTES_001")
    void 복구_대상없음_404() throws Exception {
        when(meetingMinutesService.restoreMinutes(any(), any()))
                .thenThrow(new MeetingMinutesNotFoundException(10L));

        mockMvc.perform(patch("/meetings/10/minutes/restore"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MINUTES_001"));
    }

    @Test
    @DisplayName("복구는 프로젝트 멤버가 아니면 403 MEETING_004")
    void 복구_권한없음_403() throws Exception {
        when(meetingMinutesService.restoreMinutes(any(), any()))
                .thenThrow(new NotProjectMemberException(99L));

        mockMvc.perform(patch("/meetings/10/minutes/restore"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_004"));
    }
}
