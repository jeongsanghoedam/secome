package com.ssafy.secome.ai.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ssafy.secome.ai.application.InterviewQa;
import com.ssafy.secome.ai.application.ProjectBrief;
import com.ssafy.secome.ai.application.SectionSummaryData;
import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import com.ssafy.secome.ai.application.TranscribedUtterance;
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
    private final AiServerClient client = new AiServerClient(builder, "http://ai-test");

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
    @DisplayName("recommendTemplates()는 description 을 300자로 자른다")
    void recommendTemplates_설명_절단() {
        server.expect(requestTo("http://ai-test/ai/documents/template-recommend"))
                .andRespond(withSuccess("""
                        {"recommendedTemplates": [{"title": "요구사항 명세서", "description": "%s"}],
                         "additionalTemplates": []}
                        """.formatted("설".repeat(301)), MediaType.APPLICATION_JSON));

        TemplateRecommendation recommendation = client.recommendTemplates(
                new ProjectBrief("세컴 회의 비서", "설명", List.of()));

        // 초안 생성 요청의 @Size(max = 300) 과 계약을 맞춘다 — 그대로 되실어도 400 이 나지 않게
        assertThat(recommendation.recommended().getFirst().description()).hasSize(300);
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
}
