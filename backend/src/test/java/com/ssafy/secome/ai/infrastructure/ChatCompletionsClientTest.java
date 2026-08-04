package com.ssafy.secome.ai.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.ssafy.secome.ai.application.AssistantQuestion;
import com.ssafy.secome.ai.application.AssistantSearchTooLongException;
import com.ssafy.secome.ai.application.AssistantUnavailableException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class ChatCompletionsClientTest {

    private static final String URL = "http://ai-test/ai/chat/completions";

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final ChatCompletionsClient client =
            new ChatCompletionsClient(builder.baseUrl("http://ai-test").build());

    private static AssistantQuestion question() {
        return new AssistantQuestion(7L, 42L, "우리 로그인 정책이 어떻게 돼 있어?");
    }

    @Test
    @DisplayName("질문·요청자·프로젝트를 보내고 답변 문자열을 그대로 돌려준다")
    void 요청_응답() {
        server.expect(requestTo(URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {
                          "userPrompt": "우리 로그인 정책이 어떻게 돼 있어?",
                          "memberId": 42,
                          "projectId": 7
                        }
                        """, JsonCompareMode.STRICT))
                .andRespond(withSuccess("""
                        {"summary": "구글 로그인만 지원합니다 [API 명세서](projects/7/documents/2222)."}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.answer(question()))
                .isEqualTo("구글 로그인만 지원합니다 [API 명세서](projects/7/documents/2222).");
        server.verify();
    }

    @Test
    @DisplayName("출처 링크가 섞인 마크다운을 가공하지 않는다")
    void 마크다운_무가공() {
        String raw = "결정은 **7/29** 회의에서 났습니다 [회의록](projects/7/documents/1111).\n\n- 근거 1\n- 근거 2";
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"summary\": %s}".formatted(quote(raw)), MediaType.APPLICATION_JSON));

        assertThat(client.answer(question())).isEqualTo(raw);
    }

    @Test
    @DisplayName("504는 다시 물어도 같으므로 AssistantSearchTooLongException 이다")
    void 검색_상한_초과() {
        server.expect(requestTo(URL))
                .andRespond(withStatus(HttpStatus.GATEWAY_TIMEOUT)
                        .body("{\"detail\": \"정보를 검색하는 데 너무 많은 시간이 소요되어...\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.answer(question()))
                .isInstanceOf(AssistantSearchTooLongException.class);
    }

    @Test
    @DisplayName("502는 다시 하면 될 수도 있으므로 AssistantUnavailableException 이다")
    void 생성_실패() {
        server.expect(requestTo(URL))
                .andRespond(withStatus(HttpStatus.BAD_GATEWAY)
                        .body("{\"detail\": \"AI 응답 생성 중 오류가 발생했습니다.\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.answer(question()))
                .isInstanceOf(AssistantUnavailableException.class);
    }

    @Test
    @DisplayName("답변이 비어 있으면 성공으로 넘기지 않는다")
    void 빈_답변() {
        server.expect(requestTo(URL))
                .andRespond(withSuccess("{\"summary\": \"  \"}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.answer(question()))
                .isInstanceOf(AssistantUnavailableException.class);
    }

    /** 줄바꿈이 든 문자열을 JSON 리터럴로 넣기 위한 최소 이스케이프. */
    private static String quote(String raw) {
        return "\"" + raw.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }
}
