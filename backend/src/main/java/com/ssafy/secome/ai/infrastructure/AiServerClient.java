package com.ssafy.secome.ai.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.ssafy.secome.ai.application.DocumentDrafter;
import com.ssafy.secome.ai.application.DraftSpec;
import com.ssafy.secome.ai.application.ForecastGroup;
import com.ssafy.secome.ai.application.GeneratedDraft;
import com.ssafy.secome.ai.application.GeneratedTimelineEntry;
import com.ssafy.secome.ai.application.InterviewAdvisor;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import com.ssafy.secome.ai.application.TimelineEntryComposer;
import com.ssafy.secome.ai.application.TimelinePeriodInput;
import com.ssafy.secome.project.application.ProjectInterviewPolicy;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

// ai/ FastAPI 서버 호출 경계. base-url엔 origin까지만 두고 경로는 여기서 붙인다
// (ai/docs/API.md 6.2). 인증이 없는 서버라, memberId는 호출하는 쪽(application)이
// @AuthenticationPrincipal에서 받은 값만 넣어야 한다 — 이 클래스는 그 값을 검증하지 않는다.
@Component
public class AiServerClient implements DocumentDrafter, InterviewAdvisor, TimelineEntryComposer {

    // AI 명세도 최대 5개지만, 저쪽 약속을 믿고 그대로 흘려보내지 않는다 — 이 값들은
    // 화면에 노출되고 곧 저장 슬롯을 차지한다.
    private static final int MAX_RECOMMENDED_QUESTIONS = 5;

    // documents.title 컬럼 제한과 같은 수. 넘으면 저장이 DB 에서 깨지므로 경계에서 막는다.
    private static final int MAX_TITLE_LENGTH = 300;

    // project_timeline_entries.headline 컬럼 제한과 같은 수. 위와 같은 이유다.
    private static final int MAX_HEADLINE_LENGTH = 100;

    private final RestClient restClient;
    private final ObjectMapper objectMapper;

    public AiServerClient(RestClient.Builder restClientBuilder, ObjectMapper objectMapper,
            @Value("${ai.base-url}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
        this.objectMapper = objectMapper;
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
                .map(t -> new TemplateSuggestion(t.title(), t.description()))
                .toList();
    }

    // 이미 물어본 것과 겹치지 않는 인터뷰 질문을 받아온다(ai/docs/API.md 질문 추천).
    // 가벼운 모델이라 수 초 수준이고, 저장하는 것이 없어 재시도해도 남는 흔적이 없다.
    @Override
    public List<String> recommendQuestions(ProjectBrief brief) {
        QuestionRecommendResponse response;
        try {
            response = restClient.post()
                    .uri("/ai/documents/question-recommend")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new QuestionRecommendRequest(
                            brief.projectName(), brief.projectDescription(), brief.interviewAnswers()))
                    .retrieve()
                    .body(QuestionRecommendResponse.class);
        } catch (RestClientException e) {
            throw new AiServerCommunicationException(e);
        }
        // 빈 배열은 "더 물을 것 없음"이라는 정상 응답이지만, 본문이 없거나 questions 자체가
        // 없는 것은 읽을 게 없다는 뜻이라 통신 실패로 다룬다 — 둘이 구분되는 게 핵심이다.
        if (response == null || response.questions() == null) {
            throw new AiServerCommunicationException(new IllegalStateException("질문 추천 응답에 questions 가 없다"));
        }
        return cleanUp(response.questions());
    }

    /**
     * 원소 단위로 걸러 낸다 — 추천은 서로 독립인 제안이라, 하나가 이상하다고 초안(전문 한 건)처럼
     * 전체를 실패로 다룰 이유가 없다.
     *
     * <p>길이로 거르는 것은 <b>저장 상한과 계약을 맞추기 위해서</b>다. AI 질문 스키마에는 길이
     * 제한이 없어서, 그냥 두면 상한을 넘는 질문을 화면에 보여준 뒤 사용자가 답했을 때 답변 추가가
     * 400 으로 거절하는 모순이 생긴다.
     */
    private static List<String> cleanUp(List<QuestionRecommendResponse.Question> questions) {
        return questions.stream()
                .filter(Objects::nonNull)
                .map(QuestionRecommendResponse.Question::recommendQuestion)
                .filter(Objects::nonNull)
                .map(String::trim)
                .filter(question -> !question.isEmpty()
                        && question.length() <= ProjectInterviewPolicy.QUESTION_TEXT_MAX_LENGTH)
                .distinct()
                .limit(MAX_RECOMMENDED_QUESTIONS)
                .toList();
    }

    // 서류 한 건의 초안을 받아온다(ai/docs/API.md 4.2). 여러 건은 부르는 쪽이 나눠 보낸다.
    @Override
    public GeneratedDraft generateDraft(ProjectBrief brief, DraftSpec spec) {
        DocumentGenerateResponse response;
        try {
            response = restClient.post()
                    .uri("/ai/documents/generate")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new DocumentGenerateRequest(
                            brief.projectName(), brief.projectDescription(), brief.interviewAnswers(),
                            spec.title(), spec.description(), spec.siblingTitles()))
                    .retrieve()
                    .body(DocumentGenerateResponse.class);
        } catch (RestClientException e) {
            throw new AiServerCommunicationException(e);
        }
        return validated(response);
    }

    /**
     * 저장해도 되는 응답인지 경계에서 가린다. 어긋나면 통신 실패로 올려 저장하지 않는다 — 조용히
     * 자르거나 채워 넣지 않는다는 뜻이다. 정규화된 제목은 실측이 전부 짧아서 합법적인 초과가 없고,
     * 본문이 빈 초안은 사용자에게 빈 문서를 남기느니 실패로 알리는 편이 낫다.
     */
    private static GeneratedDraft validated(DocumentGenerateResponse response) {
        if (response == null) {
            throw new AiServerCommunicationException(new IllegalStateException("초안 생성 응답 본문이 비어 있다"));
        }
        String title = response.title();
        if (title == null || title.isBlank()) {
            throw new AiServerCommunicationException(new IllegalStateException("초안 제목이 비어 있다"));
        }
        if (title.length() > MAX_TITLE_LENGTH) {
            throw new AiServerCommunicationException(
                    new IllegalStateException("초안 제목이 " + MAX_TITLE_LENGTH + "자를 넘는다: " + title.length()));
        }
        if (response.content() == null || response.content().isBlank()) {
            throw new AiServerCommunicationException(new IllegalStateException("초안 본문이 비어 있다"));
        }
        return new GeneratedDraft(title, response.content());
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

    /**
     * 한 구간의 회의록·문서 변화로 연혁 항목을 받아온다(ai/docs/API.md 4.8).
     *
     * <p><b>응답을 record 로 받지 않고 문자열 그대로 받는다.</b> 이 본문은 저장됐다가 다음 구간
     * 생성에 통째로 되돌아가는데, 타입을 거치면 우리가 모르는 필드가 그 왕복에서 사라진다.
     * 여기서는 읽어야 하는 값만 꺼내 보고 원본은 손대지 않는다 (ADR 0020).
     */
    @Override
    public GeneratedTimelineEntry compose(TimelinePeriodInput input) {
        String raw;
        try {
            raw = restClient.post()
                    .uri("/ai/projects/timeline-entry")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(toTimelineRequest(input))
                    .retrieve()
                    .body(String.class);
        } catch (RestClientException e) {
            throw new AiServerCommunicationException(e);
        }
        return toGeneratedEntry(raw);
    }

    private TimelineEntryRequest toTimelineRequest(TimelinePeriodInput input) {
        return new TimelineEntryRequest(
                input.periodLabel(),
                input.meetingNotes().stream()
                        .map(note -> new TimelineEntryRequest.MeetingNote(note.title(), note.content()))
                        .toList(),
                input.appliedDocuments(),
                input.createdDocuments(),
                readTree(input.previousEntryBody()));
    }

    /** 우리가 저장해 둔 본문이라 깨져 있을 리 없다. 깨졌다면 저장 경로의 버그이므로 조용히 넘기지 않는다. */
    private JsonNode readTree(String body) {
        if (body == null || body.isBlank()) {
            return null;
        }
        try {
            return objectMapper.readTree(body);
        } catch (JsonProcessingException e) {
            throw new AiServerCommunicationException(
                    new IllegalStateException("저장된 직전 구간 본문이 JSON 이 아니다", e));
        }
    }

    /** 저장해도 되는 응답인지 경계에서 가린다 — {@code validated} 와 같은 이유다. */
    private GeneratedTimelineEntry toGeneratedEntry(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AiServerCommunicationException(new IllegalStateException("연혁 항목 응답 본문이 비어 있다"));
        }
        JsonNode node;
        try {
            node = objectMapper.readTree(raw);
        } catch (JsonProcessingException e) {
            throw new AiServerCommunicationException(new IllegalStateException("연혁 항목 응답이 JSON 이 아니다", e));
        }

        String headline = node.path("headline").asText("").trim();
        if (headline.isEmpty()) {
            // 머리말은 연혁 카드의 본체다. 없으면 저장할 값어치가 없다.
            throw new AiServerCommunicationException(new IllegalStateException("연혁 항목 머리말이 비어 있다"));
        }
        if (headline.length() > MAX_HEADLINE_LENGTH) {
            throw new AiServerCommunicationException(new IllegalStateException(
                    "연혁 항목 머리말이 " + MAX_HEADLINE_LENGTH + "자를 넘는다: " + headline.length()));
        }

        return new GeneratedTimelineEntry(
                raw,
                headline,
                node.path("decisions").size(),
                node.path("openIssues").size(),
                node.path("resolved").size(),
                toForecastGroup(node, "NEXT"),
                toForecastGroup(node, "AFTER_NEXT"));
    }

    /**
     * 한 시야의 제안만 남긴 묶음. 그 시야에 제안이 없으면 null 이고, 그때 미래 칸은 만들지 않는다 —
     * 근거가 없어 제안을 못 한 것이므로 빈 칸이 맞다.
     */
    private ForecastGroup toForecastGroup(JsonNode node, String horizon) {
        ArrayNode picked = objectMapper.createArrayNode();
        for (JsonNode forecast : node.path("forecasts")) {
            if (horizon.equals(forecast.path("horizon").asText())) {
                picked.add(forecast);
            }
        }
        if (picked.isEmpty()) {
            return null;
        }
        ObjectNode body = objectMapper.createObjectNode();
        body.set("forecasts", picked);
        return new ForecastGroup(forecastHeadline(picked), body.toString(), picked.size());
    }

    /**
     * 근거가 가장 강한 제안의 문장. 제안 목록은 그 순서로 정렬돼 오므로 맨 앞을 쓴다.
     *
     * <p>머리말과 달리 자른다 — 모델이 쓴 머리말은 길이를 지키기로 한 약속이지만, 이건 우리가
     * 제안 문장에서 끌어다 만든 값이라 길다고 응답 전체를 버릴 이유가 없다.
     */
    private static String forecastHeadline(ArrayNode forecasts) {
        String statement = forecasts.get(0).path("statement").asText("").trim();
        if (statement.isEmpty()) {
            return "제안 " + forecasts.size() + "건";
        }
        if (statement.length() <= MAX_HEADLINE_LENGTH) {
            return statement;
        }
        // offsetByCodePoints 로 자른다. substring(0, n) 은 이모지 같은 서로게이트 쌍 한가운데를
        // 쪼개 짝 없는 문자를 남기고, 그 문자열은 저장이나 직렬화에서 뒤늦게 터진다.
        return statement.substring(0, statement.offsetByCodePoints(0,
                statement.codePointCount(0, MAX_HEADLINE_LENGTH)));
    }
}
