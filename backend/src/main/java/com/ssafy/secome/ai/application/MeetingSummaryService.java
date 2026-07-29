package com.ssafy.secome.ai.application;

import com.ssafy.secome.ai.infrastructure.AiServerClient;
import com.ssafy.secome.ai.infrastructure.FinalSummaryRequest;
import com.ssafy.secome.ai.infrastructure.TranscriptInput;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

// 다른 도메인(minutes, 이후 document)이 회의록 생성을 요청하는 경계.
// AiServerClient(infrastructure)를 직접 부르지 않고 이 계층을 거치게 해서
// 도메인 간 대화는 application을 통해서만 한다는 규칙을 지킨다.
@Service
@RequiredArgsConstructor
public class MeetingSummaryService {

    private final AiServerClient aiServerClient;

    public String generateFinalSummary(String meetingTitle, List<TranscriptInput> transcripts) {
        FinalSummaryRequest request = new FinalSummaryRequest(
                meetingTitle, null, null, null, transcripts, null);
        return aiServerClient.finalSummary(request).finalSummary();
    }
}
