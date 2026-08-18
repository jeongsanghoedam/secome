package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentRevisionApplyService;
import com.ssafy.secome.document.application.DocumentRevisionConflictException;
import com.ssafy.secome.document.application.DocumentRevisionNotCompletedException;
import com.ssafy.secome.document.application.DocumentRevisionRejectService;
import com.ssafy.secome.document.application.DocumentRevisionSuggestionNotFoundException;
import com.ssafy.secome.document.application.NotProjectMemberException;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(DocumentRevisionSuggestionController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentRevisionSuggestionControllerTest {

    private static final String APPLY_PATH = "/projects/1/document-revisions/100/apply";
    private static final String REJECT_PATH = "/projects/1/document-revisions/100/reject";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private DocumentRevisionApplyService documentRevisionApplyService;

    @MockitoBean
    private DocumentRevisionRejectService documentRevisionRejectService;

    @Test
    @DisplayName("적용 성공은 200")
    void 적용_200() throws Exception {
        doNothing().when(documentRevisionApplyService).apply(any(), any(), any());

        mockMvc.perform(post(APPLY_PATH))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 적용_멤버_아님_403() throws Exception {
        doThrow(new NotProjectMemberException(1L, 99L))
                .when(documentRevisionApplyService).apply(any(), any(), any());

        mockMvc.perform(post(APPLY_PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("제안을 찾을 수 없으면 404 REVISION_004")
    void 적용_제안_없음_404() throws Exception {
        doThrow(new DocumentRevisionSuggestionNotFoundException(100L))
                .when(documentRevisionApplyService).apply(any(), any(), any());

        mockMvc.perform(post(APPLY_PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVISION_004"));
    }

    @Test
    @DisplayName("문서를 찾을 수 없으면 404 DOC_001")
    void 적용_문서_없음_404() throws Exception {
        doThrow(new DocumentNotFoundException(UUID.fromString("11111111-1111-1111-1111-111111111111")))
                .when(documentRevisionApplyService).apply(any(), any(), any());

        mockMvc.perform(post(APPLY_PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOC_001"));
    }

    @Test
    @DisplayName("완료되지 않은 제안이면 409 REVISION_002")
    void 적용_완료_아님_409() throws Exception {
        doThrow(new DocumentRevisionNotCompletedException(100L))
                .when(documentRevisionApplyService).apply(any(), any(), any());

        mockMvc.perform(post(APPLY_PATH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVISION_002"));
    }

    @Test
    @DisplayName("검토 중 문서가 바뀌었으면 409 REVISION_003")
    void 적용_충돌_409() throws Exception {
        doThrow(new DocumentRevisionConflictException(100L))
                .when(documentRevisionApplyService).apply(any(), any(), any());

        mockMvc.perform(post(APPLY_PATH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVISION_003"));
    }

    @Test
    @DisplayName("거절 성공은 200")
    void 거절_200() throws Exception {
        doNothing().when(documentRevisionRejectService).reject(any(), any(), any());

        mockMvc.perform(post(REJECT_PATH))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 거절_멤버_아님_403() throws Exception {
        doThrow(new NotProjectMemberException(1L, 99L))
                .when(documentRevisionRejectService).reject(any(), any(), any());

        mockMvc.perform(post(REJECT_PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("제안을 찾을 수 없으면 404 REVISION_004")
    void 거절_제안_없음_404() throws Exception {
        doThrow(new DocumentRevisionSuggestionNotFoundException(100L))
                .when(documentRevisionRejectService).reject(any(), any(), any());

        mockMvc.perform(post(REJECT_PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REVISION_004"));
    }

    @Test
    @DisplayName("완료되지 않은 제안이면 409 REVISION_002")
    void 거절_완료_아님_409() throws Exception {
        doThrow(new DocumentRevisionNotCompletedException(100L))
                .when(documentRevisionRejectService).reject(any(), any(), any());

        mockMvc.perform(post(REJECT_PATH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("REVISION_002"));
    }
}
