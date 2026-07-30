package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentReferencedByMeetingException;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.application.NotDocumentAuthorException;
import com.ssafy.secome.document.application.NotProjectMemberException;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentDeleteController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentDeleteControllerTest {

    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final String PATH = "/documents/11111111-1111-1111-1111-111111111111";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentService documentService;

    @Test
    @DisplayName("삭제 정상이면 204 와 빈 본문을 반환한다")
    void 삭제_204() throws Exception {
        mockMvc.perform(delete(PATH))
                .andExpect(status().isNoContent());

        verify(documentService).deleteDocument(eq(DOCUMENT_ID), any());
    }

    @Test
    @DisplayName("작성자도 리더도 아니면 403 DOC_002")
    void 삭제_권한_없음_403() throws Exception {
        doThrow(new NotDocumentAuthorException(DOCUMENT_ID, 99L))
                .when(documentService).deleteDocument(any(), any());

        mockMvc.perform(delete(PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_002"));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 삭제_멤버_아님_403() throws Exception {
        doThrow(new NotProjectMemberException(1L, 99L))
                .when(documentService).deleteDocument(any(), any());

        mockMvc.perform(delete(PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("문서가 없으면 404 DOC_001")
    void 삭제_문서_없음_404() throws Exception {
        doThrow(new DocumentNotFoundException(DOCUMENT_ID))
                .when(documentService).deleteDocument(any(), any());

        mockMvc.perform(delete(PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOC_001"));
    }

    @Test
    @DisplayName("회의 참고 문서로 등록되어 있으면 409 DOC_005")
    void 삭제_회의_참조중_409() throws Exception {
        doThrow(new DocumentReferencedByMeetingException(DOCUMENT_ID))
                .when(documentService).deleteDocument(any(), any());

        mockMvc.perform(delete(PATH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DOC_005"));
    }
}
