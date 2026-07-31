package com.ssafy.secome.ai.application;

import com.ssafy.secome.ai.infrastructure.AiServerClient;
import com.ssafy.secome.ai.infrastructure.FinalSummaryRequest;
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

    // AI 서버가 받는 건 회의 전체 발화뿐이다. 제목·목적·세션 요약을 같이 보내도 그쪽에서
    // 조용히 버려지므로(ai/docs/API.md 4.2) 아예 넣지 않는다. 빈 목록은 422라, 비었는지
    // 판단하는 건 부르는 쪽 몫이다.
    public String generateFinalSummary(List<TranscribedUtterance> utterances) {
        return aiServerClient.finalSummary(new FinalSummaryRequest(utterances)).finalSummary();
    }
}
