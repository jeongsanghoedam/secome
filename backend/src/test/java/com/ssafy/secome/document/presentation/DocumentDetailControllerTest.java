package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.domain.DocumentCategory;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentDetailController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentDetailControllerTest {

    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID FOLDER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final String PATH = "/documents/11111111-1111-1111-1111-111111111111";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    @Test
    @DisplayName("GET 정상이면 200 과 본문을 포함한 문서를 반환한다")
    void 상세_조회_200() throws Exception {
        when(documentService.getDocument(any(), any())).thenReturn(document());

        mockMvc.perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.title").value("새코미 MVP 기획서 초안"))
                .andExpect(jsonPath("$.content").value("본문 내용"))
                .andExpect(jsonPath("$.authorId").value(10))
                .andExpect(jsonPath("$.folderId").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.updatedAt").value("2026-07-27T10:00:00Z"));
    }

    @Test
    @DisplayName("문서가 없으면 404 DOC_001")
    void 상세_조회_문서_없음_404() throws Exception {
        when(documentService.getDocument(any(), any())).thenThrow(new DocumentNotFoundException(DOCUMENT_ID));

        mockMvc.perform(get(PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOC_001"));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 상세_조회_멤버_아님_403() throws Exception {
        when(documentService.getDocument(any(), any())).thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(get(PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    private DocumentResult document() {
        return new DocumentResult(
                DOCUMENT_ID,
                1L,
                DocumentCategory.PLANNING,
                "새코미 MVP 기획서 초안",
                "본문 내용",
                10L,
                null,
                FOLDER_ID,
                LocalDateTime.parse("2026-07-16T15:30:00"),
                LocalDateTime.parse("2026-07-27T10:00:00")
        );
    }
}
