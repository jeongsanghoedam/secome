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
import com.ssafy.secome.document.application.EmptyDraftContentException;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.global.NotFoundException;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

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

    @Test
    @DisplayName("템플릿 추천의 description 은 300자로 잘라 내보낸다")
    void 템플릿_추천_설명_절단() throws Exception {
        when(documentDraftService.recommendTemplates(any(), any())).thenReturn(new TemplateRecommendation(
                List.of(new TemplateSuggestion("요구사항 명세서", "설".repeat(301))), List.of()));

        // 추천으로 받은 값을 그대로 초안 요청에 되실었을 때 우리 API 가 400 으로 거절하면 자기모순이다
        mockMvc.perform(post("/projects/1/documents/template-recommendations"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recommendedTemplates[0].description").value("설".repeat(300)));
    }

    private static final String DRAFT_URL = "/projects/1/documents/ai-drafts";

    private ResultActions 초안_요청(String body) throws Exception {
        return mockMvc.perform(post(DRAFT_URL).contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    @DisplayName("초안 생성은 201 과 id·projectId·category·title·createdAt 을 반환한다")
    void 초안_생성_201() throws Exception {
        when(documentDraftService.createDraft(eq(1L), any(), any())).thenReturn(new DocumentResult(
                DOCUMENT_ID, 1L, DocumentCategory.SPECIFICATION, "요구사항 명세서",
                "<h2>개요</h2>", 10L, null,
                LocalDateTime.of(2026, 8, 4, 12, 0), LocalDateTime.of(2026, 8, 4, 12, 0)));

        초안_요청("""
                {"title":"요구사항명세서","description":"STT 요구정의.",
                 "siblingTitles":["프로젝트 기획서","요구사항 명세서"]}
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.category").value("SPECIFICATION"))
                // 요청은 "요구사항명세서" 였지만 응답은 AI 가 고친 표준 표기다
                .andExpect(jsonPath("$.title").value("요구사항 명세서"))
                .andExpect(jsonPath("$.createdAt").value("2026-08-04T12:00:00Z"));
    }

    @Test
    @DisplayName("초안 생성은 siblingTitles 가 없어도 201 - 한 건만 만들 때다")
    void 초안_생성_sibling_생략_201() throws Exception {
        when(documentDraftService.createDraft(any(), any(), any())).thenReturn(new DocumentResult(
                DOCUMENT_ID, 1L, DocumentCategory.OTHER, "우리 팀 온보딩 문서", "<p>내용</p>", 10L, null,
                LocalDateTime.of(2026, 8, 4, 12, 0), LocalDateTime.of(2026, 8, 4, 12, 0)));

        초안_요청("""
                {"title":"우리 팀 온보딩 문서"}
                """).andExpect(status().isCreated());
    }

    @Test
    @DisplayName("초안 생성은 title 이 비면 400 COMMON_001")
    void 초안_생성_제목_공백_400() throws Exception {
        초안_요청("""
                {"title":"  ","description":"설명"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        verify(documentDraftService, never()).createDraft(any(), any(), any());
    }

    @Test
    @DisplayName("초안 생성은 title 이 300자를 넘으면 400 COMMON_001")
    void 초안_생성_제목_초과_400() throws Exception {
        초안_요청("""
                {"title":"%s"}
                """.formatted("가".repeat(301)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("초안 생성은 description 이 300자를 넘으면 400 COMMON_001")
    void 초안_생성_설명_초과_400() throws Exception {
        초안_요청("""
                {"title":"요구사항 명세서","description":"%s"}
                """.formatted("설".repeat(301)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("초안 생성은 siblingTitles 원소가 비어 있으면 400 COMMON_001")
    void 초안_생성_sibling_원소_공백_400() throws Exception {
        // 원소별 검증이 없으면 빈 제목이 그대로 프롬프트에 실린다
        초안_요청("""
                {"title":"요구사항 명세서","siblingTitles":["프로젝트 기획서","  "]}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("초안 생성은 siblingTitles 가 30건을 넘으면 400 COMMON_001")
    void 초안_생성_sibling_초과_400() throws Exception {
        String titles = IntStream.rangeClosed(1, 31)
                .mapToObj(i -> "\"서류 " + i + "\"")
                .collect(Collectors.joining(","));

        초안_요청("""
                {"title":"요구사항 명세서","siblingTitles":[%s]}
                """.formatted(titles))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("초안 생성은 변환 결과가 비면 500 COMMON_500")
    void 초안_생성_빈_본문_500() throws Exception {
        when(documentDraftService.createDraft(any(), any(), any()))
                .thenThrow(new EmptyDraftContentException("요구사항 명세서"));

        초안_요청("""
                {"title":"요구사항 명세서"}
                """)
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("COMMON_500"));
    }

    @Test
    @DisplayName("초안 생성은 프로젝트 멤버가 아니면 403 DOC_004")
    void 초안_생성_멤버_아님_403() throws Exception {
        when(documentDraftService.createDraft(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        초안_요청("""
                {"title":"요구사항 명세서"}
                """)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("초안 생성은 없는 프로젝트면 404 PROJECT_007")
    void 초안_생성_프로젝트_없음_404() throws Exception {
        when(documentDraftService.createDraft(any(), any(), any()))
                .thenThrow(new ProjectNotFoundException(1L));

        초안_요청("""
                {"title":"요구사항 명세서"}
                """)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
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
