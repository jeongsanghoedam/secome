package com.ssafy.secome.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

import com.ssafy.secome.ai.infrastructure.AiServerClient;
import com.ssafy.secome.ai.infrastructure.FinalSummaryRequest;
import com.ssafy.secome.ai.infrastructure.FinalSummaryResponse;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MeetingSummaryServiceTest {

    @Mock
    private AiServerClient aiServerClient;

    @Mock
    private AiCallLimiter aiCallLimiter;

    @InjectMocks
    private MeetingSummaryService meetingSummaryService;

    @Test
    @DisplayName("generateFinalSummary()는 발화를 그대로 요청에 싣고 결과 문자열만 꺼내 돌려준다")
    void 회의록_요약_생성() {
        List<TranscribedUtterance> utterances = List.of(
                new TranscribedUtterance(0.0, 4.24, "오늘은 로그인 방식을 정하겠습니다."));
        given(aiServerClient.finalSummary(any()))
                .willReturn(new FinalSummaryResponse("# 최종 회의록\n내용"));

        String result = meetingSummaryService.generateFinalSummary(utterances, 10L);

        assertThat(result).isEqualTo("# 최종 회의록\n내용");

        ArgumentCaptor<FinalSummaryRequest> captor = ArgumentCaptor.forClass(FinalSummaryRequest.class);
        verify(aiServerClient).finalSummary(captor.capture());
        assertThat(captor.getValue().utterances()).isEqualTo(utterances);
        // requesterId 는 한도를 세는 데만 쓴다 — 요청 DTO 에 실리지 않는다.
        verify(aiCallLimiter).requireWithinLimit(10L);
    }

    @Test
    @DisplayName("한도를 넘으면 AI 서버를 부르지 않는다")
    void 한도_초과() {
        willThrow(new AiCallRateExceededException(10L, Duration.ofSeconds(42)))
                .given(aiCallLimiter).requireWithinLimit(10L);

        assertThatThrownBy(() -> meetingSummaryService.generateFinalSummary(
                List.of(new TranscribedUtterance(0.0, 4.24, "발화")), 10L))
                .isInstanceOf(AiCallRateExceededException.class);

        verifyNoInteractions(aiServerClient);
    }
}
