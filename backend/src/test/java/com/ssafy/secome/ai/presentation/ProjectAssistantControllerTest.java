package com.ssafy.secome.ai.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.ai.application.AssistantQuestion;
import com.ssafy.secome.ai.application.AssistantSearchTooLongException;
import com.ssafy.secome.ai.application.AssistantUnavailableException;
import com.ssafy.secome.ai.application.NotProjectMemberException;
import com.ssafy.secome.ai.application.ProjectAssistantService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProjectAssistantController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProjectAssistantControllerTest {

    private static final String PATH = "/projects/7/assistant/questions";
    private static final String VALID_BODY = """
            {"question": "우리 로그인 정책이 어떻게 돼 있어?"}
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectAssistantService projectAssistantService;

    @Test
    @DisplayName("답변 마크다운을 answer 필드로 그대로 내려준다")
    void 답변() throws Exception {
        String markdown = "구글 로그인만 지원합니다 [API 명세서](projects/7/documents/2222).";
        when(projectAssistantService.answer(any(AssistantQuestion.class))).thenReturn(markdown);

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value(markdown));
    }

    @Test
    @DisplayName("비멤버는 403 AI_003")
    void 비멤버() throws Exception {
        when(projectAssistantService.answer(any(AssistantQuestion.class)))
                .thenThrow(new NotProjectMemberException(7L, 42L));

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AI_003"));
    }

    @Test
    @DisplayName("답변 생성에 실패하면 503 AI_001")
    void 생성_실패() throws Exception {
        when(projectAssistantService.answer(any(AssistantQuestion.class)))
                .thenThrow(new AssistantUnavailableException("502"));

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("AI_001"));
    }

    @Test
    @DisplayName("검색이 길어져 중단되면 504 AI_002")
    void 검색_상한_초과() throws Exception {
        when(projectAssistantService.answer(any(AssistantQuestion.class)))
                .thenThrow(new AssistantSearchTooLongException("504", new RuntimeException()));

        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isGatewayTimeout())
                .andExpect(jsonPath("$.code").value("AI_002"));
    }

    @Test
    @DisplayName("빈 질문은 유스케이스까지 가지 않는다")
    void 빈_질문() throws Exception {
        mockMvc.perform(post(PATH).contentType(MediaType.APPLICATION_JSON).content("{\"question\": \"  \"}"))
                .andExpect(status().isBadRequest());

        verify(projectAssistantService, never()).answer(any());
    }

    @Test
    @DisplayName("1000자를 넘는 질문은 유스케이스까지 가지 않는다")
    void 긴_질문() throws Exception {
        String tooLong = "가".repeat(AssistantQuestion.MAX_QUESTION_LENGTH + 1);

        mockMvc.perform(post(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\": \"%s\"}".formatted(tooLong)))
                .andExpect(status().isBadRequest());

        verify(projectAssistantService, never()).answer(any());
    }
}
