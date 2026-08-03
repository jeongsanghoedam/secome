package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.DocumentDrafter;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

// ai/ FastAPI 서버 호출 경계. base-url엔 origin까지만 두고 경로는 여기서 붙인다
// (ai/docs/API.md 6.2). 인증이 없는 서버라, memberId는 호출하는 쪽(application)이
// @AuthenticationPrincipal에서 받은 값만 넣어야 한다 — 이 클래스는 그 값을 검증하지 않는다.
@Component
public class AiServerClient implements DocumentDrafter {

    // 초안 생성 요청의 description 상한과 같은 수. 추천 응답을 그대로 초안 요청에 실었는데
    // 우리 API 가 400 으로 거절하는 자기모순을 막는다. AI 실측 최대 38자라 실제로 잘릴 일은 없다.
    private static final int MAX_DESCRIPTION_LENGTH = 300;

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

    // 프로젝트 이름·설명과 인터뷰 문답을 근거로 만들 서류를 추천받는다(ai/docs/API.md 4.3).
    // 저장하는 것이 없어 재시도해도 남는 흔적이 없다.
    @Override
    public TemplateRecommendation recommendTemplates(ProjectBrief brief) {
        TemplateRecommendResponse response;
        try {
            response = restClient.post()
                    .uri("/ai/documents/template-recommend")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new TemplateRecommendRequest(
                            brief.projectName(), brief.projectDescription(), brief.interviewAnswers()))
                    .retrieve()
                    .body(TemplateRecommendResponse.class);
        } catch (RestClientException e) {
            throw new AiServerCommunicationException(e);
        }
        // 빈 배열 두 개는 정상이지만 본문 자체가 없는 것은 다르다 — 읽을 게 없으니 통신 실패로 다룬다.
        if (response == null) {
            throw new AiServerCommunicationException(new IllegalStateException("템플릿 추천 응답 본문이 비어 있다"));
        }
        return new TemplateRecommendation(
                toSuggestions(response.recommendedTemplates()),
                toSuggestions(response.additionalTemplates()));
    }

    private static List<TemplateSuggestion> toSuggestions(List<TemplateRecommendResponse.Template> templates) {
        if (templates == null) {
            return List.of();
        }
        return templates.stream()
                .map(t -> new TemplateSuggestion(t.title(), truncate(t.description())))
                .toList();
    }

    private static String truncate(String description) {
        if (description == null || description.length() <= MAX_DESCRIPTION_LENGTH) {
            return description;
        }
        return description.substring(0, MAX_DESCRIPTION_LENGTH);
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
