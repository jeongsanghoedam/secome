package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.application.NotDocumentAuthorException;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.domain.Document;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.global.NotFoundException;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentControllerTest {

    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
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
                .andExpect(jsonPath("$.category").value("RETROSPECTIVE"))
                .andExpect(jsonPath("$.title").value("7월 회고"))
                .andExpect(jsonPath("$.content").value("회고 내용"))
                .andExpect(jsonPath("$.authorId").value(10))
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

    // id 와 감사 시각은 영속화될 때 채워지므로 빌더로는 못 넣는다. 응답 매핑을 확인하려면 직접 심는다.
    private Document updatedDocument() {
        Document document = Document.builder()
                .projectId(1L)
                .category(DocumentCategory.RETROSPECTIVE)
                .title("7월 회고")
                .content("회고 내용")
                .authorId(10L)
                .build();
        ReflectionTestUtils.setField(document, "id", DOCUMENT_ID);
        ReflectionTestUtils.setField(document, "createdAt", LocalDateTime.parse("2026-07-20T10:00:00"));
        ReflectionTestUtils.setField(document, "updatedAt", LocalDateTime.parse("2026-07-25T15:30:00"));
        return document;
    }
}
