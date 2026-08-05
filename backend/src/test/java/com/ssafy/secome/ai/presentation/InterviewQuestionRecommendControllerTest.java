package com.ssafy.secome.ai.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.ai.application.InterviewQuestionRecommendService;
import com.ssafy.secome.ai.application.InterviewQuestionRecommendation;
import com.ssafy.secome.ai.application.NotProjectMemberException;
import com.ssafy.secome.ai.infrastructure.AiServerCommunicationException;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(InterviewQuestionRecommendController.class)
@AutoConfigureMockMvc(addFilters = false)
class InterviewQuestionRecommendControllerTest {

    private static final String URL = "/projects/1/interview-question-recommendations";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private InterviewQuestionRecommendService interviewQuestionRecommendService;

    @Test
    @DisplayName("추천은 200 과 질문·누적 개수·상한을 반환한다")
    void 추천_200() throws Exception {
        when(interviewQuestionRecommendService.recommendQuestions(eq(1L), any()))
                .thenReturn(new InterviewQuestionRecommendation(
                        List.of("타깃 사용자 그룹은 누구인가요?"), 10, 30));

        mockMvc.perform(post(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions[0]").value("타깃 사용자 그룹은 누구인가요?"))
                .andExpect(jsonPath("$.totalCount").value(10))
                .andExpect(jsonPath("$.maxCount").value(30));
    }

    @Test
    @DisplayName("추천은 질문이 비어도 200 - 더 물을 것 없음이라는 정상 신호다")
    void 추천_빈_목록_200() throws Exception {
        when(interviewQuestionRecommendService.recommendQuestions(any(), any()))
                .thenReturn(new InterviewQuestionRecommendation(List.of(), 30, 30));

        mockMvc.perform(post(URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.questions").isEmpty())
                .andExpect(jsonPath("$.totalCount").value(30));
    }

    @Test
    @DisplayName("추천은 프로젝트 멤버가 아니면 403 AI_003")
    void 추천_멤버_아님_403() throws Exception {
        when(interviewQuestionRecommendService.recommendQuestions(any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(post(URL))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("AI_003"));
    }

    @Test
    @DisplayName("추천은 없는 프로젝트면 404 PROJECT_007")
    void 추천_프로젝트_없음_404() throws Exception {
        when(interviewQuestionRecommendService.recommendQuestions(any(), any()))
                .thenThrow(new ProjectNotFoundException(1L));

        mockMvc.perform(post(URL))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    @Test
    @DisplayName("추천은 AI 서버 호출이 실패하면 500 COMMON_500")
    void 추천_AI_실패_500() throws Exception {
        when(interviewQuestionRecommendService.recommendQuestions(any(), any()))
                .thenThrow(new AiServerCommunicationException(new IllegalStateException("타임아웃")));

        mockMvc.perform(post(URL))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("COMMON_500"));
    }
}
