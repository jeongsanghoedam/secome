package com.ssafy.secome.ai.infrastructure;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

// ai/ FastAPI 서버 호출 경계. base-url엔 origin까지만 두고 경로는 여기서 붙인다
// (ai/docs/API.md 6.2). 인증이 없는 서버라, memberId는 호출하는 쪽(application)이
// @AuthenticationPrincipal에서 받은 값만 넣어야 한다 — 이 클래스는 그 값을 검증하지 않는다.
@Component
public class AiServerClient {

    private final RestClient restClient;

    public AiServerClient(RestClient.Builder restClientBuilder, @Value("${ai.base-url}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    // 회의 종료 처리: 최종 회의록 + 문서 갱신 제안을 한 문자열로 반환(ai/docs/API.md 4.7).
    // 호출부가 헤딩("## 최종 회의록" / "## 문서 갱신 제안") 기준으로 쪼개야 한다.
    public FinalizeMeetingResponse finalize(FinalizeMeetingRequest request) {
        try {
            return restClient.post()
                    .uri("/ai/meetings/finalize")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(FinalizeMeetingResponse.class);
        } catch (RestClientException e) {
            // 4xx/5xx 응답·연결 실패·타임아웃 전부 여기로 온다 — 경계에서 우리 예외로 변환 (ADR 0010)
            throw new AiServerCommunicationException(e);
        }
    }

    // 최종 회의록만 생성(RAG 없음, ai/docs/API.md 4.4).
    public FinalSummaryResponse finalSummary(FinalSummaryRequest request) {
        try {
            return restClient.post()
                    .uri("/ai/meetings/final-summary")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(FinalSummaryResponse.class);
        } catch (RestClientException e) {
            throw new AiServerCommunicationException(e);
        }
    }

    // 회의록 + 문서 제목 목록만 보고 고칠 문서 제목을 추린다(ai/docs/API.md 4.5).
    public RevisionDocumentResponse revisionDocument(RevisionDocumentRequest request) {
        try {
            return restClient.post()
                    .uri("/ai/documents/revision-document")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(RevisionDocumentResponse.class);
        } catch (RestClientException e) {
            throw new AiServerCommunicationException(e);
        }
    }

    // 문서 1건을 회의록 근거로 고쳐 전문으로 돌려받는다(ai/docs/API.md 4.6).
    public RevisionSuggestResponse revisionSuggest(RevisionSuggestRequest request) {
        try {
            return restClient.post()
                    .uri("/ai/documents/revision-suggest")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .body(RevisionSuggestResponse.class);
        } catch (RestClientException e) {
            throw new AiServerCommunicationException(e);
        }
    }
}
