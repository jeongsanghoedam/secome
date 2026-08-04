package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.DocumentDetailResult;
import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.DocumentResult;
import com.ssafy.secome.document.application.DocumentService;
import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.folder.application.FolderNotFoundException;
import com.ssafy.secome.folder.application.FolderPathSegment;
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

@WebMvcTest(DocumentDetailController.class)
@AutoConfigureMockMvc(addFilters = false)
class DocumentDetailControllerTest {

    private static final UUID DOCUMENT_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID FOLDER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID PARENT_FOLDER_ID = UUID.fromString("33333333-3333-3333-3333-333333333333");
    private static final String PATH = "/documents/11111111-1111-1111-1111-111111111111";
    private static final String MOVE_PATH = PATH + "/move";

    private static final String UPDATE_BODY = """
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
    @DisplayName("GET 정상이면 200 과 본문·폴더 경로를 포함한 문서를 반환한다")
    void 상세_조회_200() throws Exception {
        when(documentService.getDocumentDetail(any(), any())).thenReturn(detail());

        mockMvc.perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.title").value("새코미 MVP 기획서 초안"))
                .andExpect(jsonPath("$.content").value("본문 내용"))
                .andExpect(jsonPath("$.authorId").value(10))
                .andExpect(jsonPath("$.folderId").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.folderPath.length()").value(2))
                .andExpect(jsonPath("$.folderPath[0].name").value("기획"))
                .andExpect(jsonPath("$.folderPath[1].id").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.folderPath[1].name").value("MVP"))
                .andExpect(jsonPath("$.updatedAt").value("2026-07-27T10:00:00Z"));
    }

    @Test
    @DisplayName("최상위 문서는 폴더 경로가 빈 배열이다")
    void 상세_조회_최상위_경로_빈배열() throws Exception {
        when(documentService.getDocumentDetail(any(), any()))
                .thenReturn(new DocumentDetailResult(document(), List.of()));

        mockMvc.perform(get(PATH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folderPath.length()").value(0));
    }

    @Test
    @DisplayName("문서가 없으면 404 DOC_001")
    void 상세_조회_문서_없음_404() throws Exception {
        when(documentService.getDocumentDetail(any(), any())).thenThrow(new DocumentNotFoundException(DOCUMENT_ID));

        mockMvc.perform(get(PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOC_001"));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 상세_조회_멤버_아님_403() throws Exception {
        when(documentService.getDocumentDetail(any(), any())).thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(get(PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("PATCH 이동 정상이면 200 과 옮겨진 위치를 반환한다")
    void 이동_200() throws Exception {
        when(documentService.moveDocument(any(), any(), any())).thenReturn(document());

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"folderId":"22222222-2222-2222-2222-222222222222"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.folderId").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.title").value("새코미 MVP 기획서 초안"))
                .andExpect(jsonPath("$.content").doesNotExist());
    }

    @Test
    @DisplayName("folderId 를 null 로 보내면 200 이고 응답의 folderId 도 null")
    void 이동_최상위_200() throws Exception {
        when(documentService.moveDocument(any(), any(), any())).thenReturn(new DocumentResult(
                DOCUMENT_ID, 1L, DocumentCategory.PLANNING, "새코미 MVP 기획서 초안", "본문 내용", 10L, null,
                LocalDateTime.parse("2026-07-16T15:30:00"), LocalDateTime.parse("2026-07-27T10:00:00")));

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"folderId":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.folderId").doesNotExist());
    }

    @Test
    @DisplayName("대상 폴더가 다른 프로젝트면 404 FOLDER_001")
    void 이동_폴더_없음_404() throws Exception {
        when(documentService.moveDocument(any(), any(), any()))
                .thenThrow(new FolderNotFoundException(FOLDER_ID));

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"folderId":"22222222-2222-2222-2222-222222222222"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FOLDER_001"));
    }

    @Test
    @DisplayName("멤버가 아니면 이동도 403 DOC_004")
    void 이동_멤버_아님_403() throws Exception {
        when(documentService.moveDocument(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"folderId":null}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    private DocumentDetailResult detail() {
        return new DocumentDetailResult(
                document(),
                List.of(
                        new FolderPathSegment(PARENT_FOLDER_ID, "기획"),
                        new FolderPathSegment(FOLDER_ID, "MVP")
                )
        );
    }

    @Test
    @DisplayName("PUT 정상이면 200 과 수정된 문서를 반환한다")
    void 수정_200() throws Exception {
        when(documentService.updateDocument(any(), any(), any())).thenReturn(document());

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_BODY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.category").value("PLANNING"))
                .andExpect(jsonPath("$.title").value("새코미 MVP 기획서 초안"))
                .andExpect(jsonPath("$.content").value("본문 내용"))
                .andExpect(jsonPath("$.authorId").value(10))
                .andExpect(jsonPath("$.folderId").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.updatedAt").value("2026-07-27T10:00:00Z"));

        verify(documentService).updateDocument(eq(DOCUMENT_ID), any(), any());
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

        verify(documentService, never()).updateDocument(any(), any(), any());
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

        verify(documentService, never()).updateDocument(any(), any(), any());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 수정_멤버_아님_403() throws Exception {
        when(documentService.updateDocument(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_BODY))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("문서가 없으면 404 DOC_001")
    void 수정_문서_없음_404() throws Exception {
        when(documentService.updateDocument(any(), any(), any()))
                .thenThrow(new DocumentNotFoundException(DOCUMENT_ID));

        mockMvc.perform(put(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(UPDATE_BODY))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("DOC_001"));
    }

    @Test
    @DisplayName("PATCH 이름 변경 정상이면 200 과 바뀐 제목을 반환한다")
    void 이름_변경_200() throws Exception {
        when(documentService.renameDocument(any(), any(), any())).thenReturn(document());

        mockMvc.perform(patch(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"새 제목"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(DOCUMENT_ID.toString()))
                .andExpect(jsonPath("$.folderId").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.title").value("새코미 MVP 기획서 초안"))
                .andExpect(jsonPath("$.content").doesNotExist());
    }

    @Test
    @DisplayName("title 이 공백이면 400 COMMON_001 이고 서비스는 호출되지 않는다")
    void 이름_변경_제목_공백_400() throws Exception {
        mockMvc.perform(patch(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        verify(documentService, never()).renameDocument(any(), any(), any());
    }

    @Test
    @DisplayName("멤버가 아니면 이름 변경도 403 DOC_004")
    void 이름_변경_멤버_아님_403() throws Exception {
        when(documentService.renameDocument(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(patch(PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"새 제목"}
                                """))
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
                FOLDER_ID,
                LocalDateTime.parse("2026-07-16T15:30:00"),
                LocalDateTime.parse("2026-07-27T10:00:00")
        );
    }
}
