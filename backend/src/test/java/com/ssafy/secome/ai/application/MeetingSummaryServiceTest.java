package com.ssafy.secome.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.ai.infrastructure.AiServerClient;
import com.ssafy.secome.ai.infrastructure.FinalSummaryRequest;
import com.ssafy.secome.ai.infrastructure.FinalSummaryResponse;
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

    @InjectMocks
    private MeetingSummaryService meetingSummaryService;

    @Test
    @DisplayName("generateFinalSummary()는 발화를 그대로 요청에 싣고 결과 문자열만 꺼내 돌려준다")
    void 회의록_요약_생성() {
        List<TranscribedUtterance> utterances = List.of(
                new TranscribedUtterance(0.0, 4.24, "오늘은 로그인 방식을 정하겠습니다."));
        given(aiServerClient.finalSummary(any()))
                .willReturn(new FinalSummaryResponse("# 최종 회의록\n내용"));

        String result = meetingSummaryService.generateFinalSummary(utterances);

        assertThat(result).isEqualTo("# 최종 회의록\n내용");

        ArgumentCaptor<FinalSummaryRequest> captor = ArgumentCaptor.forClass(FinalSummaryRequest.class);
        verify(aiServerClient).finalSummary(captor.capture());
        assertThat(captor.getValue().utterances()).isEqualTo(utterances);
    }
}
