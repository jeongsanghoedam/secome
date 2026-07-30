package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.application.NotDocumentAuthorException;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.global.NotFoundException;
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

    @Test
    @DisplayName("PUT 정상이면 200 과 수정된 문서를 반환한다")
    void 수정_200() throws Exception {
        when(documentService.updateDocument(any(), any(), any(), any())).thenReturn(updatedDocument());

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.category").value("RETROSPECTIVE"))
                .andExpect(jsonPath("$.title").value("7월 회고"))
                .andExpect(jsonPath("$.content").value("회고 내용"))
                .andExpect(jsonPath("$.authorId").value(10))
                .andExpect(jsonPath("$.folderId").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.updatedAt").value("2026-07-25T15:30:00Z"));

        verify(documentService).updateDocument(eq(1L), eq(DOCUMENT_ID), any(), any());
    }

    @Test
    @DisplayName("title 이 비어 있으면 400 COMMON_001 이고 서비스는 호출되지 않는다")
    void 수정_제목_누락_400() throws Exception {
        String body = """
                {
                  "category": "RETROSPECTIVE",
                  "title": "  ",
                  "content": "회고 내용"
                }
                """;

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        verify(documentService, never()).updateDocument(any(), any(), any(), any());
    }

    @Test
    @DisplayName("category 가 없으면 400 COMMON_001")
    void 수정_카테고리_누락_400() throws Exception {
        String body = """
                {
                  "title": "7월 회고",
                  "content": "회고 내용"
                }
                """;

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("존재하지 않는 카테고리면 400 DOC_003 (필수값 누락과 구분된다)")
    void 수정_잘못된_카테고리_400() throws Exception {
        String body = """
                {
                  "category": "NOT_A_REAL_CATEGORY",
                  "title": "7월 회고",
                  "content": "회고 내용"
                }
                """;

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("DOC_003"))
                .andExpect(jsonPath("$.path").value(PATH));

        verify(documentService, never()).updateDocument(any(), any(), any(), any());
    }

    @Test
    @DisplayName("작성자가 아니면 403 DOC_002")
    void 수정_권한_없음_403() throws Exception {
        when(documentService.updateDocument(any(), any(), any(), any()))
                .thenThrow(new NotDocumentAuthorException(DOCUMENT_ID, 99L));

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_002"));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 수정_멤버_아님_403() throws Exception {
        when(documentService.updateDocument(any(), any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("문서가 없으면 404 DOC_001")
    void 수정_문서_없음_404() throws Exception {
        when(documentService.updateDocument(any(), any(), any(), any()))
                .thenThrow(new DocumentNotFoundException(DOCUMENT_ID));

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOC_001"));
    }

    @Test
    @DisplayName("프로젝트가 없으면 404 COMMON_004")
    void 수정_프로젝트_없음_404() throws Exception {
        when(documentService.updateDocument(any(), any(), any(), any()))
                .thenThrow(new NotFoundException("존재하지 않는 프로젝트입니다: 1"));

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("COMMON_004"));
    }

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
