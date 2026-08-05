package com.ssafy.secome.document.presentation;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentRevisionAlreadyInProgressException;
import com.ssafy.secome.document.application.DocumentRevisionJobService;
import com.ssafy.secome.document.application.DocumentRevisionPollingService;
import com.ssafy.secome.document.application.DocumentRevisionRecommendationResult;
import com.ssafy.secome.document.application.DocumentRevisionRecommendationService;
import com.ssafy.secome.document.application.DocumentRevisionSuggestionResult;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.document.domain.RevisionStatus;
import com.ssafy.secome.minutes.application.MeetingMinutesNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentRevisionController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentRevisionControllerTest {

    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String RECOMMENDATIONS_PATH = "/projects/1/meetings/2/document-revisions/recommendations";
    private static final String JOB_PATH = "/projects/1/meetings/2/document-revisions";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentRevisionRecommendationService documentRevisionRecommendationService;

    @MockitoBean
    private DocumentRevisionJobService documentRevisionJobService;

    @MockitoBean
    private DocumentRevisionPollingService documentRevisionPollingService;

    @Test
    @DisplayName("추천 목록 조회는 200 과 추천 문서 목록을 반환한다")
    void 추천_조회_200() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any()))
                .thenReturn(List.of(new DocumentRevisionRecommendationResult(
                        DOCUMENT_ID, "API 명세서", DocumentCategory.SPECIFICATION)));

        mockMvc.perform(post(RECOMMENDATIONS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations[0].documentId").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.recommendations[0].title").value("API 명세서"))
                .andExpect(jsonPath("$.recommendations[0].category").value("SPECIFICATION"));
    }

    @Test
    @DisplayName("고칠 문서가 없으면 200 과 빈 배열을 반환한다")
    void 추천_조회_빈결과_200() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(post(RECOMMENDATIONS_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendations").isEmpty());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 추천_조회_멤버_아님_403() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(post(RECOMMENDATIONS_PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("회의록이 아직 없으면 404 MINUTES_001")
    void 추천_조회_회의록_없음_404() throws Exception {
        when(documentRevisionRecommendationService.recommend(any(), any(), any()))
                .thenThrow(new MeetingMinutesNotFoundException(2L));

        mockMvc.perform(post(RECOMMENDATIONS_PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("MINUTES_001"));
    }

    @Test
    @DisplayName("잡 생성은 202 와 suggestionIds 를 반환한다")
    void 잡_생성_202() throws Exception {
        when(documentRevisionJobService.createJob(any(), any(), any(), any())).thenReturn(List.of(101L, 102L));

        mockMvc.perform(post(JOB_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentIds\": [\"" + DOCUMENT_ID + "\"]}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.suggestionIds[0]").value(101))
                .andExpect(jsonPath("$.suggestionIds[1]").value(102));
    }

    @Test
    @DisplayName("documentIds가 빈 배열이면 400 COMMON_001")
    void 잡_생성_빈_문서목록_400() throws Exception {
        mockMvc.perform(post(JOB_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentIds\": []}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 잡_생성_멤버_아님_403() throws Exception {
        when(documentRevisionJobService.createJob(any(), any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(post(JOB_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentIds\": [\"" + DOCUMENT_ID + "\"]}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("요청한 문서를 찾을 수 없으면 404 DOC_001")
    void 잡_생성_문서_없음_404() throws Exception {
        when(documentRevisionJobService.createJob(any(), any(), any(), any()))
                .thenThrow(new DocumentNotFoundException(DOCUMENT_ID));

        mockMvc.perform(post(JOB_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentIds\": [\"" + DOCUMENT_ID + "\"]}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOC_001"));
    }

    @Test
    @DisplayName("이미 진행 중인 갱신 잡이 있으면 409 REVISION_001")
    void 잡_생성_이미_진행중_409() throws Exception {
        when(documentRevisionJobService.createJob(any(), any(), any(), any()))
                .thenThrow(new DocumentRevisionAlreadyInProgressException(2L));

        mockMvc.perform(post(JOB_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"documentIds\": [\"" + DOCUMENT_ID + "\"]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVISION_001"));
    }

    @Test
    @DisplayName("폴링은 200 과 제안 목록을 반환한다")
    void 폴링_200() throws Exception {
        when(documentRevisionPollingService.getSuggestions(any(), any(), any()))
                .thenReturn(List.of(new DocumentRevisionSuggestionResult(
                        101L, DOCUMENT_ID, "API 명세서", RevisionStatus.COMPLETED,
                        "원문", "고친 전문", null, LocalDateTime.parse("2026-08-03T10:00:00"))));

        mockMvc.perform(get(JOB_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions[0].suggestionId").value(101))
                .andExpect(jsonPath("$.suggestions[0].documentId").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.suggestions[0].documentTitle").value("API 명세서"))
                .andExpect(jsonPath("$.suggestions[0].status").value("COMPLETED"))
                .andExpect(jsonPath("$.suggestions[0].originalContent").value("원문"))
                .andExpect(jsonPath("$.suggestions[0].suggestedContent").value("고친 전문"));
    }

    @Test
    @DisplayName("이 회의에 잡이 없으면 200 과 빈 배열을 반환한다")
    void 폴링_빈결과_200() throws Exception {
        when(documentRevisionPollingService.getSuggestions(any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(get(JOB_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions").isEmpty());
    }

    @Test
    @DisplayName("PENDING인 제안은 본문 필드가 응답에 없다")
    void 폴링_진행중_본문_없음() throws Exception {
        when(documentRevisionPollingService.getSuggestions(any(), any(), any()))
                .thenReturn(List.of(new DocumentRevisionSuggestionResult(
                        101L, DOCUMENT_ID, "API 명세서", RevisionStatus.PENDING,
                        null, null, null, LocalDateTime.parse("2026-08-03T10:00:00"))));

        mockMvc.perform(get(JOB_PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions[0].status").value("PENDING"))
                .andExpect(jsonPath("$.suggestions[0].originalContent").value(nullValue()));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 폴링_멤버_아님_403() throws Exception {
        when(documentRevisionPollingService.getSuggestions(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(get(JOB_PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }
}
