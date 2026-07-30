package com.ssafy.secome.meeting.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.FinishSessionRecordingService;
import com.ssafy.secome.meeting.application.InvalidWebhookSignatureException;
import com.ssafy.secome.meeting.application.RecordingFinished;
import com.ssafy.secome.meeting.infrastructure.LiveKitWebhookVerifier;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(LiveKitWebhookController.class)
@AutoConfigureMockMvc(addFilters = false)
class LiveKitWebhookControllerTest {

    // LiveKit 이 실제로 쓰는 타입. 흔한 application/json 이 아니라서 consumes 를 열어둬야 한다.
    private static final MediaType WEBHOOK_JSON = MediaType.valueOf("application/webhook+json");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private LiveKitWebhookVerifier liveKitWebhookVerifier;

    @MockitoBean
    private FinishSessionRecordingService finishSessionRecordingService;

    private RecordingFinished finished() {
        return RecordingFinished.completed(
                "EG_abc", "meetings/10/sessions/100.ogg", Instant.now(), Instant.now());
    }

    @Test
    @DisplayName("application/webhook+json 으로 와도 받아 처리하고 200 을 준다")
    void 웹훅_타입을_받는다() throws Exception {
        when(liveKitWebhookVerifier.verify(any(), any())).thenReturn(Optional.of(finished()));

        mockMvc.perform(post("/webhooks/livekit")
                        .contentType(WEBHOOK_JSON)
                        .header("Authorization", "signed-token")
                        .content("{\"event\":\"egress_ended\"}"))
                .andExpect(status().isOk());

        verify(finishSessionRecordingService).apply(any());
    }

    @Test
    @DisplayName("관심 없는 사건이어도 200 이다 — 2xx 가 아니면 LiveKit 이 계속 다시 보낸다")
    void 관심_없는_사건도_200() throws Exception {
        when(liveKitWebhookVerifier.verify(any(), any())).thenReturn(Optional.empty());

        mockMvc.perform(post("/webhooks/livekit")
                        .contentType(WEBHOOK_JSON)
                        .header("Authorization", "signed-token")
                        .content("{\"event\":\"room_started\"}"))
                .andExpect(status().isOk());

        verify(finishSessionRecordingService, never()).apply(any());
    }

    @Test
    @DisplayName("서명이 유효하지 않으면 401 이다")
    void 서명_실패는_401() throws Exception {
        when(liveKitWebhookVerifier.verify(any(), any()))
                .thenThrow(new InvalidWebhookSignatureException("서명 없음"));

        mockMvc.perform(post("/webhooks/livekit")
                        .contentType(WEBHOOK_JSON)
                        .header("Authorization", "forged")
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Authorization 헤더가 없어도 400 이 아니라 검증 단계까지 간다")
    void 헤더가_없어도_검증까지_간다() throws Exception {
        when(liveKitWebhookVerifier.verify(any(), any()))
                .thenThrow(new InvalidWebhookSignatureException("서명 없음"));

        mockMvc.perform(post("/webhooks/livekit")
                        .contentType(WEBHOOK_JSON)
                        .content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
