package com.ssafy.secome.ai.infrastructure;

import com.ssafy.secome.ai.application.AssistantQuestion;
import com.ssafy.secome.ai.application.AssistantSearchTooLongException;
import com.ssafy.secome.ai.application.AssistantUnavailableException;
import com.ssafy.secome.ai.application.ProjectAssistant;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * {@link ProjectAssistant} 를 {@code ai} 서버 호출로 구현한다.
 *
 * <p>{@link AiServerClient} 와 나눈 것은 <b>기다리는 시간이 다르기 때문</b>이다 — 요약은 회의 종료
 * 시 한 번 도는 200초짜리이고, 이쪽은 사용자가 화면 앞에서 기다리는 30초짜리다.
 *
 * <p>답변 문자열은 손대지 않고 그대로 올려보낸다. 출처 링크의 형식은 AI 서버가 소유한다
 * ({@code docs/adr/0014-thin-project-assistant-integration.md}).
 */
@Component
public class ChatCompletionsClient implements ProjectAssistant {

    private final RestClient restClient;

    public ChatCompletionsClient(RestClient projectAssistantRestClient) {
        this.restClient = projectAssistantRestClient;
    }

    @Override
    public String answer(AssistantQuestion question) {
        ChatCompletionsResponse response = request(question);
        if (response == null || response.summary() == null || response.summary().isBlank()) {
            throw new AssistantUnavailableException("AI 서버가 빈 답변을 돌려줬습니다.");
        }
        return response.summary();
    }

    private ChatCompletionsResponse request(AssistantQuestion question) {
        try {
            return restClient.post()
                    .uri("/ai/chat/completions")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new ChatCompletionsRequest(
                            question.question(), question.memberId(), question.projectId()))
                    .retrieve()
                    .body(ChatCompletionsResponse.class);
        } catch (HttpServerErrorException.GatewayTimeout e) {
            // 504 — 자료를 뒤지는 횟수 상한에 걸렸다. 같은 질문을 다시 보내도 같은 자리에서 걸린다.
            throw new AssistantSearchTooLongException(e.getResponseBodyAsString(), e);
        } catch (RestClientException e) {
            // 나머지(502·타임아웃·연결 실패)는 다음번엔 될 수도 있다. 422도 여기로 오는데, 그건
            // 우리가 필드를 잘못 보낸 것이라 재시도로 낫지 않는다 — 대신 로그의 원인에 남는다.
            throw new AssistantUnavailableException(e.toString(), e);
        }
    }
}
