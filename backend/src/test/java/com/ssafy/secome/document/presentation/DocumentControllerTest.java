package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.ai.application.TemplateRecommendation;
import com.ssafy.secome.ai.application.TemplateSuggestion;
import com.ssafy.secome.ai.infrastructure.AiServerCommunicationException;
import com.ssafy.secome.document.application.DocumentDraftService;
import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.project.application.ProjectNotFoundException;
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

@WebMvcTest(DocumentController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentControllerTest {

    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID FOLDER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String PATH = "/projects/1/documents/11111111-1111-1111-1111-111111111111";

    private static final String VALID_BODY = """
            {
              "category": "RETROSPECTIVE",
              "title": "7월 회고",
              "content": "회고 내용"
            }
            """;

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    @MockitoBean
    private DocumentDraftService documentDraftService;

    @Test
    @DisplayName("목록 조회는 200 과 문서 목록을 반환하되 본문(content)은 싣지 않는다")
    void 목록_조회_200() throws Exception {
        when(documentService.getDocuments(any(), any(), any())).thenReturn(List.of(updatedDocument()));

        mockMvc.perform(get("/projects/1/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$[0].projectId").value(1))
                .andExpect(jsonPath("$[0].category").value("RETROSPECTIVE"))
                .andExpect(jsonPath("$[0].title").value("7월 회고"))
                .andExpect(jsonPath("$[0].authorId").value(10))
                .andExpect(jsonPath("$[0].folderId").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$[0].createdAt").value("2026-07-20T10:00:00Z"))
                .andExpect(jsonPath("$[0].updatedAt").value("2026-07-25T15:30:00Z"))
                .andExpect(jsonPath("$[0].content").doesNotExist());
    }

    @Test
    @DisplayName("목록 조회는 문서가 없으면 200 과 빈 배열을 반환한다")
    void 목록_조회_빈결과_200() throws Exception {
        when(documentService.getDocuments(any(), any(), any())).thenReturn(List.of());

        mockMvc.perform(get("/projects/1/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("목록 조회는 프로젝트 멤버가 아니면 403 DOC_004")
    void 목록_조회_멤버_아님_403() throws Exception {
        when(documentService.getDocuments(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(get("/projects/1/documents"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("템플릿 추천은 200 과 추천·추가 두 목록을 반환한다")
    void 템플릿_추천_200() throws Exception {
        when(documentDraftService.recommendTemplates(eq(1L), any())).thenReturn(new TemplateRecommendation(
                List.of(new TemplateSuggestion("요구사항 명세서", "STT 요구정의.")),
                List.of(new TemplateSuggestion("API 명세서", "인증·업로드 API."))));

        mockMvc.perform(post("/projects/1/documents/template-recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedTemplates[0].title").value("요구사항 명세서"))
                .andExpect(jsonPath("$.recommendedTemplates[0].description").value("STT 요구정의."))
                .andExpect(jsonPath("$.additionalTemplates[0].title").value("API 명세서"));
    }

    @Test
    @DisplayName("템플릿 추천은 두 목록이 모두 비어도 200 이다")
    void 템플릿_추천_빈_목록_200() throws Exception {
        when(documentDraftService.recommendTemplates(any(), any()))
                .thenReturn(new TemplateRecommendation(List.of(), List.of()));

        // 프론트가 실패가 아니라 "추천 없음 — 직접 입력으로 진행" 경로로 다뤄야 한다
        mockMvc.perform(post("/projects/1/documents/template-recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedTemplates").isEmpty())
                .andExpect(jsonPath("$.additionalTemplates").isEmpty());
    }

    @Test
    @DisplayName("템플릿 추천은 없는 프로젝트면 404 PROJECT_007")
    void 템플릿_추천_프로젝트_없음_404() throws Exception {
        when(documentDraftService.recommendTemplates(any(), any()))
                .thenThrow(new ProjectNotFoundException(1L));

        mockMvc.perform(post("/projects/1/documents/template-recommendations"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    @Test
    @DisplayName("템플릿 추천은 프로젝트 멤버가 아니면 403 DOC_004")
    void 템플릿_추천_멤버_아님_403() throws Exception {
        when(documentDraftService.recommendTemplates(any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(post("/projects/1/documents/template-recommendations"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("템플릿 추천은 AI 서버 호출이 실패하면 500 COMMON_500")
    void 템플릿_추천_AI_실패_500() throws Exception {
        when(documentDraftService.recommendTemplates(any(), any()))
                .thenThrow(new AiServerCommunicationException(new IllegalStateException("타임아웃")));

        mockMvc.perform(post("/projects/1/documents/template-recommendations"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("COMMON_500"));
    }

    private DocumentResult updatedDocument() {
        return new DocumentResult(
                DOCUMENT_ID,
                1L,
                DocumentCategory.RETROSPECTIVE,
                "7월 회고",
                "회고 내용",
                10L,
                FOLDER_ID,
                LocalDateTime.parse("2026-07-20T10:00:00"),
                LocalDateTime.parse("2026-07-25T15:30:00")
        );
    }
}
