package com.ssafy.secome.meeting.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.meeting.application.NotMeetingParticipantException;
import com.ssafy.secome.meeting.application.ReferenceDocumentResult;
import com.ssafy.secome.meeting.application.ReferenceDocumentService;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ReferenceDocumentController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReferenceDocumentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReferenceDocumentService referenceDocumentService;

    private static final UUID DOC_A = UUID.fromString("11111111-1111-1111-1111-111111111111");

    private static final String VALID_BODY = """
            {
              "documentIds": ["11111111-1111-1111-1111-111111111111"]
            }
            """;

    @Test
    @DisplayName("PUT 정상이면 200 과 문서 목록을 반환한다")
    void 교체_200() throws Exception {
        when(referenceDocumentService.replace(any(), any(), any()))
                .thenReturn(List.of(new ReferenceDocumentResult(DOC_A)));

        mockMvc.perform(put("/meetings/10/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentId").value(DOC_A.toString()));
    }

    @Test
    @DisplayName("PUT documentIds 가 없으면 400 COMMON_001")
    void 교체_null_400() throws Exception {
        mockMvc.perform(put("/meetings/10/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));
    }

    @Test
    @DisplayName("PUT 참가자가 아니면 403 MEETING_005")
    void 교체_권한없음_403() throws Exception {
        when(referenceDocumentService.replace(any(), any(), any()))
                .thenThrow(new NotMeetingParticipantException(99L));

        mockMvc.perform(put("/meetings/10/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(VALID_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("MEETING_005"));
    }

    @Test
    @DisplayName("PUT 중복 documentId 는 Set 으로 중복 제거되어 서비스에 전달된다")
    void 교체_중복제거() throws Exception {
        when(referenceDocumentService.replace(any(), any(), any())).thenReturn(List.of());

        String duplicated = """
                {
                  "documentIds": [
                    "11111111-1111-1111-1111-111111111111",
                    "11111111-1111-1111-1111-111111111111"
                  ]
                }
                """;

        mockMvc.perform(put("/meetings/10/documents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(duplicated))
                .andExpect(status().isOk());

        ArgumentCaptor<Set<UUID>> captor = ArgumentCaptor.forClass(Set.class);
        verify(referenceDocumentService).replace(eq(10L), any(), captor.capture());
        assertThat(captor.getValue()).containsExactly(DOC_A);
    }

    @Test
    @DisplayName("GET 이면 200 과 문서 목록을 반환한다")
    void 조회_200() throws Exception {
        when(referenceDocumentService.getDocuments(eq(10L), any()))
                .thenReturn(List.of(new ReferenceDocumentResult(DOC_A)));

        mockMvc.perform(get("/meetings/10/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].documentId").value(DOC_A.toString()));
    }

    @Test
    @DisplayName("GET 문서가 없으면 200 과 빈 배열")
    void 조회_빈결과_200() throws Exception {
        when(referenceDocumentService.getDocuments(eq(10L), any())).thenReturn(List.of());

        mockMvc.perform(get("/meetings/10/documents"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
