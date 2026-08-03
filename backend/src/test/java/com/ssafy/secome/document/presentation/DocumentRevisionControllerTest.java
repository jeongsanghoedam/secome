package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentRevisionRecommendationResult;
import com.ssafy.secome.document.application.DocumentRevisionRecommendationService;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.minutes.application.MeetingMinutesNotFoundException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentRevisionController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentRevisionControllerTest {

    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String PATH = "/projects/1/meetings/2/document-revisions/recommendations";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentRevisionRecommendationService documentRevisionRecommendationService;

    @Test
    @DisplayName("추천 목록 조회는 200 과 추천 문서 목록을 반환한다")
    void 추천_조회_200() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any()))
                .thenReturn(List.of(new DocumentRevisionRecommendationResult(
                        DOCUMENT_ID, "API 명세서", DocumentCategory.SPECIFICATION)));

        mockMvc.perform(post(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations[0].documentId").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.recommendations[0].title").value("API 명세서"))
                .andExpect(jsonPath("$.recommendations[0].category").value("SPECIFICATION"));
    }

    @Test
    @DisplayName("고칠 문서가 없으면 200 과 빈 배열을 반환한다")
    void 추천_조회_빈결과_200() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(post(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations").isEmpty());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 추천_조회_멤버_아님_403() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(post(PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("회의록이 아직 없으면 404 MINUTES_001")
    void 추천_조회_회의록_없음_404() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any()))
                .thenThrow(new MeetingMinutesNotFoundException(2L));

        mockMvc.perform(post(PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MINUTES_001"));
    }
}
