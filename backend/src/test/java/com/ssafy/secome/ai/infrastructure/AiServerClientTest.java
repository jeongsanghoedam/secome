package com.ssafy.secome.ai.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.ssafy.secome.ai.application.DraftSpec;
import com.ssafy.secome.ai.application.GeneratedDraft;
import com.ssafy.secome.ai.application.GeneratedTimelineEntry;
import com.ssafy.secome.ai.application.InterviewQa;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.SectionSummaryData;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import com.ssafy.secome.ai.application.TranscribedUtterance;
import com.ssafy.secome.ai.application.TimelineMeetingNote;
import com.ssafy.secome.ai.application.TimelinePeriodInput;
import com.ssafy.secome.ai.application.TranscriptInput;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class AiServerClientTest {

    // MockRestServiceServer는 builder에 mock factory를 심어야 해서, AiServerClient가
    // 직접 build()하기 전에 먼저 bindTo()로 바인딩해야 한다 (AiRestClientConfig의
    // 타임아웃 커스터마이저는 여기 없음 — 순서상 개입할 수 없어서 테스트에선 적용 안 됨).
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final AiServerClient client = new AiServerClient(builder, new ObjectMapper(), "http://ai-test");

    @Test
    @DisplayName("finalize()는 회의 종료 요청을 보내고 응답을 그대로 역직렬화한다")
    void finalize_요청_응답() {
        server.expect(requestTo("http://ai-test/ai/meetings/finalize"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess("""
                        {
                          "meetingTitle": "API 규격 확정 회의",
                          "result": "## 최종 회의록\\n내용\\n\\n## 문서 갱신 제안\\n내용",
                          "referencedDocuments": [
                            {"title": "요구사항 정의서", "category": "SPECIFICATION"}
                          ]
                        }
                        """, MediaType.APPLICATION_JSON));

        FinalizeMeetingResponse response = client.finalize(new FinalizeMeetingRequest(
                1L, 1L, "API 규격 확정 회의",
                List.of(new SectionSummaryData("로그인 방식 논의", "구글 로그인 단일화 확정.")),
                List.of(new TranscriptInput("김철수", "구글 로그인으로 단일화하죠.", "10:05"))));

        server.verify();
        assertThat(response.meetingTitle()).isEqualTo("API 규격 확정 회의");
        assertThat(response.result()).contains("## 최종 회의록", "## 문서 갱신 제안");
        assertThat(response.referencedDocuments())
                .containsExactly(new ReferencedDocument("요구사항 정의서", "SPECIFICATION"));
    }

    @Test
    @DisplayName("finalize()는 AI 서버가 5xx를 주면 AiServerCommunicationException으로 변환한다")
    void finalize_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/meetings/finalize"))
                .andRespond(withServerError());

        // RestClient 예외가 이 경계 밖으로 새지 않는지 확인 (ADR 0010)
        assertThatThrownBy(() -> client.finalize(new FinalizeMeetingRequest(1L, 1L, "제목", null, null)))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("FinalizeMeetingRequest는 sectionSummaries/transcripts를 안 주면 빈 리스트로 채운다")
    void 선택필드_기본값() {
        FinalizeMeetingRequest request = new FinalizeMeetingRequest(1L, 1L, "제목", null, null);

        assertThat(request.sectionSummaries()).isEmpty();
        assertThat(request.transcripts()).isEmpty();
    }

    @Test
    @DisplayName("finalSummary()는 회의록 생성 요청을 보내고 응답을 그대로 역직렬화한다")
    void finalSummary_요청_응답() {
        server.expect(requestTo("http://ai-test/ai/meetings/final-summary"))
                .andExpect(method(HttpMethod.POST))
                // 본문 형태를 못 박는다. 옛 이름(transcripts)이나 여분 필드로 나가면 AI 서버가 422다.
                .andExpect(content().json("""
                        {"utterances": [
                          {"startSeconds": 0.0, "endSeconds": 4.24, "text": "오늘은 로그인 방식을 정하겠습니다."}
                        ]}
                        """, JsonCompareMode.STRICT))
                .andRespond(withSuccess("""
                        {"finalSummary": "# 최종 회의록\\n## 결정 사항\\n..."}
                        """, MediaType.APPLICATION_JSON));

        FinalSummaryResponse response = client.finalSummary(new FinalSummaryRequest(
                List.of(new TranscribedUtterance(0.0, 4.24, "오늘은 로그인 방식을 정하겠습니다."))));

        server.verify();
        assertThat(response.finalSummary()).contains("# 최종 회의록");
    }

    @Test
    @DisplayName("finalSummary()는 AI 서버가 5xx를 주면 AiServerCommunicationException으로 변환한다")
    void finalSummary_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/meetings/final-summary"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.finalSummary(
                new FinalSummaryRequest(List.of(new TranscribedUtterance(0.0, 1.0, "안녕하세요.")))))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("revisionDocument()는 갱신 대상 선별 요청을 보내고 응답을 그대로 역직렬화한다")
    void revisionDocument_요청_응답() {
        server.expect(requestTo("http://ai-test/ai/documents/revision-document"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess("""
                        {"titles": ["API 명세서", "요구사항 명세서"]}
                        """, MediaType.APPLICATION_JSON));

        RevisionDocumentResponse response = client.revisionDocument(new RevisionDocumentRequest(
                "# 로그인 방식 확정 회의\n## 결정 사항\n- 구글 로그인 단일화",
                List.of("API 명세서", "요구사항 명세서", "화면 설계서")));

        server.verify();
        assertThat(response.titles()).containsExactly("API 명세서", "요구사항 명세서");
    }

    @Test
    @DisplayName("revisionDocument()는 AI 서버가 5xx를 주면 AiServerCommunicationException으로 변환한다")
    void revisionDocument_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/documents/revision-document"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.revisionDocument(
                new RevisionDocumentRequest("회의록", List.of("문서 제목"))))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("revisionSuggest()는 문서 갱신 요청을 보내고 고친 전문을 그대로 역직렬화한다")
    void revisionSuggest_요청_응답() {
        server.expect(requestTo("http://ai-test/ai/documents/revision-suggest"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andRespond(withSuccess("""
                        {"title": "API 명세서", "content": "# API 명세서\\n고친 본문"}
                        """, MediaType.APPLICATION_JSON));

        RevisionSuggestResponse response = client.revisionSuggest(
                new RevisionSuggestRequest("API 명세서", "# API 명세서\n원문", "회의록 내용"));

        server.verify();
        assertThat(response.title()).isEqualTo("API 명세서");
        assertThat(response.content()).isEqualTo("# API 명세서\n고친 본문");
    }

    @Test
    @DisplayName("revisionSuggest()는 AI 서버가 5xx를 주면 AiServerCommunicationException으로 변환한다")
    void revisionSuggest_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/documents/revision-suggest"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.revisionSuggest(
                new RevisionSuggestRequest("제목", "본문", "회의록")))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("recommendTemplates()는 인터뷰 문답을 questions 로 실어 보내고 두 목록으로 돌려준다")
    void recommendTemplates_요청_응답() {
        server.expect(requestTo("http://ai-test/ai/documents/template-recommend"))
                .andExpect(method(HttpMethod.POST))
                // 본문 형태를 못 박는다. interviewAnswers 같은 옛 이름으로 나가면 AI 서버가 문답을 통째로 무시한다.
                .andExpect(content().json("""
                        {"projectName": "세컴 회의 비서",
                         "projectDescription": "회의 음성을 STT로 받아 회의록을 만드는 협업 툴",
                         "questions": [{"question": "팀 규모는 어떻게 되나요?", "answer": "6명"}]}
                        """, JsonCompareMode.STRICT))
                .andRespond(withSuccess("""
                        {"recommendedTemplates": [{"title": "요구사항 명세서", "description": "STT 요구정의."}],
                         "additionalTemplates": [{"title": "API 명세서", "description": "인증·업로드 API."}]}
                        """, MediaType.APPLICATION_JSON));

        TemplateRecommendation recommendation = client.recommendTemplates(new ProjectBrief(
                "세컴 회의 비서",
                "회의 음성을 STT로 받아 회의록을 만드는 협업 툴",
                List.of(new InterviewQa("팀 규모는 어떻게 되나요?", "6명"))));

        server.verify();
        assertThat(recommendation.recommended())
                .containsExactly(new TemplateSuggestion("요구사항 명세서", "STT 요구정의."));
        assertThat(recommendation.additional())
                .containsExactly(new TemplateSuggestion("API 명세서", "인증·업로드 API."));
    }

    @Test
    @DisplayName("recommendTemplates()는 두 목록이 모두 비어도 정상 응답으로 다룬다")
    void recommendTemplates_빈_추천() {
        server.expect(requestTo("http://ai-test/ai/documents/template-recommend"))
                .andRespond(withSuccess("""
                        {"recommendedTemplates": [], "additionalTemplates": []}
                        """, MediaType.APPLICATION_JSON));

        TemplateRecommendation recommendation = client.recommendTemplates(
                new ProjectBrief("세컴 회의 비서", "", List.of()));

        assertThat(recommendation.recommended()).isEmpty();
        assertThat(recommendation.additional()).isEmpty();
    }

    @Test
    @DisplayName("recommendTemplates()는 응답 본문이 비면 AiServerCommunicationException으로 변환한다")
    void recommendTemplates_빈_본문() {
        server.expect(requestTo("http://ai-test/ai/documents/template-recommend"))
                .andRespond(withSuccess());

        assertThatThrownBy(() -> client.recommendTemplates(
                new ProjectBrief("세컴 회의 비서", "설명", List.of())))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("recommendTemplates()는 AI 서버가 5xx를 주면 AiServerCommunicationException으로 변환한다")
    void recommendTemplates_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/documents/template-recommend"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.recommendTemplates(
                new ProjectBrief("세컴 회의 비서", "설명", List.of())))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    private static final ProjectBrief BRIEF = new ProjectBrief("세컴 회의 비서", "설명", List.of());
    private static final DraftSpec SPEC = new DraftSpec("요구사항 명세서", "STT 요구정의.", List.of());

    // 초안 응답이 어긋난 경우를 한 곳에 모은다. 어느 쪽이든 저장하지 않고 통신 실패로 올린다.
    private void 초안_응답이(String json) {
        server.expect(requestTo("http://ai-test/ai/documents/generate"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("generateDraft()는 프로젝트 설명과 서류 주문을 한 본문에 실어 보낸다")
    void generateDraft_요청_응답() {
        server.expect(requestTo("http://ai-test/ai/documents/generate"))
                .andExpect(method(HttpMethod.POST))
                // 본문 형태를 못 박는다. 키 하나만 어긋나도 AI 서버가 그 값을 통째로 무시한다.
                .andExpect(content().json("""
                        {"projectName": "세컴 회의 비서",
                         "projectDescription": "회의 음성을 STT로 받는 협업 툴",
                         "questions": [{"question": "팀 규모는?", "answer": "6명"}],
                         "title": "요구사항 명세서",
                         "description": "STT 요구정의.",
                         "siblingTitles": ["프로젝트 기획서", "요구사항 명세서"]}
                        """, JsonCompareMode.STRICT))
                .andRespond(withSuccess("""
                        {"title": "요구사항 명세서", "content": "# 요구사항 명세서\\n\\n## 개요\\n내용"}
                        """, MediaType.APPLICATION_JSON));

        GeneratedDraft draft = client.generateDraft(
                new ProjectBrief("세컴 회의 비서", "회의 음성을 STT로 받는 협업 툴",
                        List.of(new InterviewQa("팀 규모는?", "6명"))),
                new DraftSpec("요구사항 명세서", "STT 요구정의.",
                        List.of("프로젝트 기획서", "요구사항 명세서")));

        server.verify();
        assertThat(draft.title()).isEqualTo("요구사항 명세서");
        assertThat(draft.content()).isEqualTo("# 요구사항 명세서\n\n## 개요\n내용");
    }

    @Test
    @DisplayName("generateDraft()는 요청 제목과 다른 정규화된 제목을 그대로 받아 넘긴다")
    void generateDraft_정규화된_제목() {
        초안_응답이("""
                {"title": "프로젝트 기획서", "content": "# 프로젝트 기획서\\n내용"}
                """);

        // 저장도 표시도 응답 제목을 따라야 표기가 흩어지지 않는다
        GeneratedDraft draft = client.generateDraft(BRIEF, new DraftSpec("프로젝트기획서", null, null));

        assertThat(draft.title()).isEqualTo("프로젝트 기획서");
    }

    @Test
    @DisplayName("generateDraft()는 제목이 정확히 300자면 통과시킨다")
    void generateDraft_제목_경계() {
        초안_응답이("""
                {"title": "%s", "content": "본문"}
                """.formatted("가".repeat(300)));

        assertThat(client.generateDraft(BRIEF, SPEC).title()).hasSize(300);
    }

    @Test
    @DisplayName("generateDraft()는 제목이 300자를 넘으면 AiServerCommunicationException으로 변환한다")
    void generateDraft_제목_초과() {
        초안_응답이("""
                {"title": "%s", "content": "본문"}
                """.formatted("가".repeat(301)));

        // 조용히 자르지 않는다 — documents.title 제한을 넘는 값을 저장할 수 없다
        assertThatThrownBy(() -> client.generateDraft(BRIEF, SPEC))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("generateDraft()는 제목이 비면 AiServerCommunicationException으로 변환한다")
    void generateDraft_제목_없음() {
        초안_응답이("""
                {"title": "   ", "content": "본문"}
                """);

        assertThatThrownBy(() -> client.generateDraft(BRIEF, SPEC))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("generateDraft()는 본문이 비면 AiServerCommunicationException으로 변환한다")
    void generateDraft_본문_없음() {
        초안_응답이("""
                {"title": "요구사항 명세서", "content": ""}
                """);

        // 빈 문서를 남기느니 실패로 알린다
        assertThatThrownBy(() -> client.generateDraft(BRIEF, SPEC))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("generateDraft()는 응답 본문이 비면 AiServerCommunicationException으로 변환한다")
    void generateDraft_빈_본문() {
        server.expect(requestTo("http://ai-test/ai/documents/generate"))
                .andRespond(withSuccess());

        assertThatThrownBy(() -> client.generateDraft(BRIEF, SPEC))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("generateDraft()는 AI 서버가 5xx를 주면 AiServerCommunicationException으로 변환한다")
    void generateDraft_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/documents/generate"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.generateDraft(BRIEF, SPEC))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    private void 질문_추천_응답이(String json) {
        server.expect(requestTo("http://ai-test/ai/documents/question-recommend"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));
    }

    @Test
    @DisplayName("recommendQuestions()는 문답을 실어 보내고 recommendQuestion 껍데기를 벗겨 돌려준다")
    void recommendQuestions_요청_응답() {
        server.expect(requestTo("http://ai-test/ai/documents/question-recommend"))
                .andExpect(method(HttpMethod.POST))
                // 본문 형태를 못 박는다. 키가 어긋나면 AI 서버가 문답을 통째로 무시한다.
                .andExpect(content().json("""
                        {"projectName": "세컴 회의 비서",
                         "projectDescription": "설명",
                         "questions": [{"question": "팀 규모는?", "answer": "6명"}]}
                        """, JsonCompareMode.STRICT))
                .andRespond(withSuccess("""
                        {"questions": [{"recommendQuestion": "타깃 사용자는 누구인가요?"},
                                       {"recommendQuestion": "핵심 기능의 우선순위는?"}]}
                        """, MediaType.APPLICATION_JSON));

        List<String> questions = client.recommendQuestions(new ProjectBrief(
                "세컴 회의 비서", "설명", List.of(new InterviewQa("팀 규모는?", "6명"))));

        server.verify();
        assertThat(questions).containsExactly("타깃 사용자는 누구인가요?", "핵심 기능의 우선순위는?");
    }

    @Test
    @DisplayName("recommendQuestions()는 빈 배열을 정상 응답으로 다룬다 - 더 물을 것 없음")
    void recommendQuestions_빈_추천() {
        질문_추천_응답이("""
                {"questions": []}
                """);

        assertThat(client.recommendQuestions(BRIEF)).isEmpty();
    }

    @Test
    @DisplayName("recommendQuestions()는 쓸 수 없는 원소만 걸러 내고 나머지는 살린다")
    void recommendQuestions_원소_필터() {
        질문_추천_응답이("""
                {"questions": [{"recommendQuestion": "  살아남는 질문  "},
                               {"recommendQuestion": null},
                               {"recommendQuestion": "   "},
                               {"recommendQuestion": "%s"},
                               {"recommendQuestion": "%s"}]}
                """.formatted("길".repeat(501), "긴".repeat(500)));

        // 하나가 이상하다고 전체를 실패로 다루지 않는다 - 추천은 서로 독립인 제안이다
        List<String> questions = client.recommendQuestions(BRIEF);

        assertThat(questions).hasSize(2);
        assertThat(questions.getFirst()).isEqualTo("살아남는 질문");   // trim 됨
        // 저장 상한과 계약을 맞춘다 - 501자는 빼고 정확히 500자는 통과
        assertThat(questions.getLast()).hasSize(500);
    }

    @Test
    @DisplayName("recommendQuestions()는 같은 질문을 하나로 줄인다")
    void recommendQuestions_중복_제거() {
        질문_추천_응답이("""
                {"questions": [{"recommendQuestion": "타깃 사용자는?"},
                               {"recommendQuestion": "타깃 사용자는?"},
                               {"recommendQuestion": "예산은?"}]}
                """);

        assertThat(client.recommendQuestions(BRIEF)).containsExactly("타깃 사용자는?", "예산은?");
    }

    @Test
    @DisplayName("recommendQuestions()는 5개를 넘게 오면 잘라 낸다")
    void recommendQuestions_개수_절단() {
        질문_추천_응답이("""
                {"questions": [{"recommendQuestion": "질문1"}, {"recommendQuestion": "질문2"},
                               {"recommendQuestion": "질문3"}, {"recommendQuestion": "질문4"},
                               {"recommendQuestion": "질문5"}, {"recommendQuestion": "질문6"}]}
                """);

        // AI 명세도 최대 5개지만 저쪽 약속을 믿고 흘려보내지 않는다 - 곧 저장 슬롯을 차지하는 값이다
        assertThat(client.recommendQuestions(BRIEF))
                .containsExactly("질문1", "질문2", "질문3", "질문4", "질문5");
    }

    @Test
    @DisplayName("recommendQuestions()는 questions 필드가 없으면 AiServerCommunicationException으로 변환한다")
    void recommendQuestions_필드_누락() {
        질문_추천_응답이("""
                {}
                """);

        assertThatThrownBy(() -> client.recommendQuestions(BRIEF))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("recommendQuestions()는 questions 가 명시적 null 이어도 AiServerCommunicationException으로 변환한다")
    void recommendQuestions_명시적_null() {
        질문_추천_응답이("""
                {"questions": null}
                """);

        // 빈 배열(정상)과 달리 읽을 게 없다는 뜻이다
        assertThatThrownBy(() -> client.recommendQuestions(BRIEF))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("recommendQuestions()는 응답 본문이 비면 AiServerCommunicationException으로 변환한다")
    void recommendQuestions_빈_본문() {
        server.expect(requestTo("http://ai-test/ai/documents/question-recommend"))
                .andRespond(withSuccess());

        assertThatThrownBy(() -> client.recommendQuestions(BRIEF))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("recommendQuestions()는 AI 서버가 non-2xx를 주면 AiServerCommunicationException으로 변환한다")
    void recommendQuestions_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/documents/question-recommend"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.recommendQuestions(BRIEF))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    // --- 연혁 항목 (ai/docs/API.md 4.8) ----------------------------------------

    private static final String TIMELINE_RESPONSE = """
            {
              "headline": "반품 30일로 확대",
              "decisions": [{"statement": "반품 30일"}, {"statement": "검수 후 환불"}],
              "openIssues": [{"statement": "재공지 담당 미정"}],
              "resolved": [],
              "forecasts": [
                {"horizon": "NEXT", "statement": "담당 지정", "reason": "보류 안건", "confidence": "HIGH"},
                {"horizon": "AFTER_NEXT", "statement": "PG 심사", "reason": "리드타임", "confidence": "LOW"},
                {"horizon": "NEXT", "statement": "문구 수정", "reason": "담당 미정", "confidence": "HIGH"}
              ],
              "forecastReview": [{"statement": "지난 제안", "verdict": "DONE"}],
              "우리가모르는필드": "여기 남아 있어야 한다"
            }""";

    private static TimelinePeriodInput timelineInput(String previousBody) {
        return new TimelinePeriodInput(
                "2026-08-03 ~ 2026-08-09",
                List.of(new TimelineMeetingNote("3차 회의", "# 회의록")),
                List.of("요구사항 명세서"),
                List.of(),
                previousBody);
    }

    @Test
    @DisplayName("compose()는 응답 본문을 손대지 않고 그대로 담는다 — 다음 구간에 통째로 되돌아가야 한다")
    void compose_본문을_그대로_담는다() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess(TIMELINE_RESPONSE, MediaType.APPLICATION_JSON));

        GeneratedTimelineEntry entry = client.compose(timelineInput(null));

        assertThat(entry.body()).isEqualTo(TIMELINE_RESPONSE);
        // 우리가 모르는 필드가 왕복에서 사라지지 않는다는 것이 이 테스트의 요점이다
        assertThat(entry.body()).contains("우리가모르는필드");
    }

    @Test
    @DisplayName("compose()는 접힌 카드가 쓸 숫자를 본문에서 세어 둔다")
    void compose_숫자를_세어_둔다() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andRespond(withSuccess(TIMELINE_RESPONSE, MediaType.APPLICATION_JSON));

        GeneratedTimelineEntry entry = client.compose(timelineInput(null));

        assertThat(entry.headline()).isEqualTo("반품 30일로 확대");
        assertThat(entry.decisionCount()).isEqualTo(2);
        assertThat(entry.openIssueCount()).isEqualTo(1);
        assertThat(entry.resolvedCount()).isZero();
    }

    @Test
    @DisplayName("compose()는 제안을 시야별로 갈라 담는다 — 화면이 두 칸으로 나뉘어 있다")
    void compose_제안을_시야별로_나눈다() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andRespond(withSuccess(TIMELINE_RESPONSE, MediaType.APPLICATION_JSON));

        GeneratedTimelineEntry entry = client.compose(timelineInput(null));

        assertThat(entry.next().count()).isEqualTo(2);
        assertThat(entry.next().headline()).isEqualTo("담당 지정");
        assertThat(entry.next().body()).contains("담당 지정", "문구 수정").doesNotContain("PG 심사");
        assertThat(entry.afterNext().count()).isEqualTo(1);
        assertThat(entry.afterNext().body()).contains("PG 심사").doesNotContain("담당 지정");
    }

    @Test
    @DisplayName("compose()는 제안이 없는 시야를 빈 값으로 둔다 — 근거가 없어 못 한 것이라 빈 칸이 맞다")
    void compose_제안이_없는_시야는_빈_값이다() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andRespond(withSuccess("""
                        {"headline": "머리말", "forecasts": []}""", MediaType.APPLICATION_JSON));

        GeneratedTimelineEntry entry = client.compose(timelineInput(null));

        assertThat(entry.next()).isNull();
        assertThat(entry.afterNext()).isNull();
    }

    @Test
    @DisplayName("compose()는 직전 구간 본문을 요청에 그대로 싣는다")
    void compose_직전_본문을_그대로_싣는다() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andExpect(content().json("""
                        {"previousEntry": {"headline": "지난주", "forecasts": []}}"""))
                .andRespond(withSuccess(TIMELINE_RESPONSE, MediaType.APPLICATION_JSON));

        client.compose(timelineInput("{\"headline\":\"지난주\",\"forecasts\":[]}"));

        server.verify();
    }

    @Test
    @DisplayName("compose()는 머리말이 비면 통신 실패로 다룬다 — 머리말 없는 카드는 저장할 값어치가 없다")
    void compose_머리말이_비면_실패다() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andRespond(withSuccess("""
                        {"headline": "  ", "decisions": []}""", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.compose(timelineInput(null)))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("compose()는 응답이 JSON 이 아니면 통신 실패로 다룬다")
    void compose_JSON_이_아니면_실패다() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andRespond(withSuccess("not json", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.compose(timelineInput(null)))
                .isInstanceOf(AiServerCommunicationException.class);
    }

    @Test
    @DisplayName("compose()는 AI 서버가 non-2xx를 주면 AiServerCommunicationException으로 변환한다")
    void compose_서버_오류() {
        server.expect(requestTo("http://ai-test/ai/projects/timeline-entry"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.compose(timelineInput(null)))
                .isInstanceOf(AiServerCommunicationException.class);
    }
}
