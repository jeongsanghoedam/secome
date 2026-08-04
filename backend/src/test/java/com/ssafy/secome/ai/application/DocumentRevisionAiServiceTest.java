package com.ssafy.secome.ai.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;

import com.ssafy.secome.ai.infrastructure.AiServerClient;
import com.ssafy.secome.ai.infrastructure.RevisionDocumentRequest;
import com.ssafy.secome.ai.infrastructure.RevisionDocumentResponse;
import com.ssafy.secome.ai.infrastructure.RevisionSuggestRequest;
import com.ssafy.secome.ai.infrastructure.RevisionSuggestResponse;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class DocumentRevisionAiServiceTest {

    @Mock
    private AiServerClient aiServerClient;

    @InjectMocks
    private DocumentRevisionAiService documentRevisionAiService;

    @Test
    @DisplayName("recommendTitlesToRevise()는 회의록·제목 목록을 그대로 요청에 싣고 titles만 꺼내 돌려준다")
    void 갱신_대상_추천() {
        given(aiServerClient.revisionDocument(any()))
                .willReturn(new RevisionDocumentResponse(List.of("API 명세서")));

        List<String> result = documentRevisionAiService.recommendTitlesToRevise(
                "회의록 내용", List.of("API 명세서", "기획서"));

        assertThat(result).containsExactly("API 명세서");

        ArgumentCaptor<RevisionDocumentRequest> captor = ArgumentCaptor.forClass(RevisionDocumentRequest.class);
        verify(aiServerClient).revisionDocument(captor.capture());
        assertThat(captor.getValue().meetingNote()).isEqualTo("회의록 내용");
        assertThat(captor.getValue().documentTitles()).containsExactly("API 명세서", "기획서");
    }

    @Test
    @DisplayName("reviseDocument()는 제목·본문·회의록을 그대로 요청에 싣고 고친 전문만 꺼내 돌려준다")
    void 문서_갱신() {
        given(aiServerClient.revisionSuggest(any()))
                .willReturn(new RevisionSuggestResponse("API 명세서", "고친 전문"));

        String result = documentRevisionAiService.reviseDocument("API 명세서", "원문", "회의록 내용");

        assertThat(result).isEqualTo("고친 전문");

        ArgumentCaptor<RevisionSuggestRequest> captor = ArgumentCaptor.forClass(RevisionSuggestRequest.class);
        verify(aiServerClient).revisionSuggest(captor.capture());
        assertThat(captor.getValue().title()).isEqualTo("API 명세서");
        assertThat(captor.getValue().content()).isEqualTo("원문");
        assertThat(captor.getValue().meetingNote()).isEqualTo("회의록 내용");
    }
}
