package com.ssafy.secome.folder.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.folder.application.FolderCycleException;
import com.ssafy.secome.folder.application.FolderNotFoundException;
import com.ssafy.secome.folder.application.FolderResult;
import com.ssafy.secome.folder.application.FolderService;
import com.ssafy.secome.folder.application.NotProjectMemberException;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FolderController.class)
@AutoConfigureMockMvc(addFilters = false)
class FolderControllerTest {

    private static final UUID FOLDER_ID = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
    private static final String DELETE_PATH = "/folders/aaaaaaaa-0000-0000-0000-000000000000";
    private static final String MOVE_PATH = "/folders/aaaaaaaa-0000-0000-0000-000000000000/move";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FolderService folderService;

    @Test
    @DisplayName("POST 정상이면 201 과 만들어진 폴더를 반환한다")
    void 생성_201() throws Exception {
        when(folderService.createFolder(any(), any(), any())).thenReturn(new FolderResult(
                FOLDER_ID, 1L, null, "기획", LocalDateTime.parse("2026-07-29T10:00:00")));

        mockMvc.perform(post("/projects/1/folders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"기획"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.projectId").value(1))
                .andExpect(jsonPath("$.parentId").doesNotExist())
                .andExpect(jsonPath("$.name").value("기획"))
                .andExpect(jsonPath("$.createdAt").value("2026-07-29T10:00:00Z"));

        verify(folderService).createFolder(eq(1L), any(), any());
    }

    @Test
    @DisplayName("name 이 비어 있으면 400 COMMON_001 이고 서비스는 호출되지 않는다")
    void 생성_이름_누락_400() throws Exception {
        mockMvc.perform(post("/projects/1/folders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"  "}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("COMMON_001"));

        verify(folderService, never()).createFolder(any(), any(), any());
    }

    @Test
    @DisplayName("멤버가 아니면 403 FOLDER_002")
    void 생성_멤버_아님_403() throws Exception {
        when(folderService.createFolder(any(), any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(post("/projects/1/folders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"기획"}
                                """))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FOLDER_002"));
    }

    @Test
    @DisplayName("상위 폴더가 이 프로젝트에 없으면 404 FOLDER_001")
    void 생성_상위_폴더_없음_404() throws Exception {
        when(folderService.createFolder(any(), any(), any()))
                .thenThrow(new FolderNotFoundException(FOLDER_ID));

        mockMvc.perform(post("/projects/1/folders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"MVP","parentId":"aaaaaaaa-0000-0000-0000-000000000000"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FOLDER_001"));
    }

    @Test
    @DisplayName("프로젝트가 없으면 404 PROJECT_007")
    void 생성_프로젝트_없음_404() throws Exception {
        when(folderService.createFolder(any(), any(), any()))
                .thenThrow(new ProjectNotFoundException(999L));

        mockMvc.perform(post("/projects/999/folders")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"기획"}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    @Test
    @DisplayName("DELETE 정상이면 204")
    void 삭제_204() throws Exception {
        mockMvc.perform(delete(DELETE_PATH))
                .andExpect(status().isNoContent());

        verify(folderService).deleteFolder(eq(FOLDER_ID), any());
    }

    @Test
    @DisplayName("없는 폴더를 지우면 404 FOLDER_001")
    void 삭제_폴더_없음_404() throws Exception {
        doThrow(new FolderNotFoundException(FOLDER_ID)).when(folderService).deleteFolder(any(), any());

        mockMvc.perform(delete(DELETE_PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FOLDER_001"));
    }

    @Test
    @DisplayName("멤버가 아니면 삭제도 403 FOLDER_002")
    void 삭제_멤버_아님_403() throws Exception {
        doThrow(new NotProjectMemberException(1L, 99L)).when(folderService).deleteFolder(any(), any());

        mockMvc.perform(delete(DELETE_PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FOLDER_002"));
    }

    @Test
    @DisplayName("PATCH 정상이면 200 과 옮겨진 폴더를 반환한다")
    void 이동_200() throws Exception {
        UUID parentId = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000000");
        when(folderService.moveFolder(any(), any(), any())).thenReturn(new FolderResult(
                FOLDER_ID, 1L, parentId, "기획", LocalDateTime.parse("2026-07-29T10:00:00")));

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parentId":"bbbbbbbb-0000-0000-0000-000000000000"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(FOLDER_ID.toString()))
                .andExpect(jsonPath("$.parentId").value(parentId.toString()))
                .andExpect(jsonPath("$.name").value("기획"));
    }

    @Test
    @DisplayName("parentId 를 null 로 보내면 최상위로 — 응답의 parentId 도 null")
    void 이동_최상위_200() throws Exception {
        when(folderService.moveFolder(any(), any(), any())).thenReturn(new FolderResult(
                FOLDER_ID, 1L, null, "기획", LocalDateTime.parse("2026-07-29T10:00:00")));

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parentId":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.parentId").doesNotExist());
    }

    @Test
    @DisplayName("자기 자신이나 하위로 옮기면 409 FOLDER_003")
    void 이동_사이클_409() throws Exception {
        when(folderService.moveFolder(any(), any(), any()))
                .thenThrow(new FolderCycleException(FOLDER_ID, FOLDER_ID));

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parentId":"aaaaaaaa-0000-0000-0000-000000000000"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("FOLDER_003"));
    }

    @Test
    @DisplayName("대상 폴더가 없으면 404 FOLDER_001")
    void 이동_폴더_없음_404() throws Exception {
        when(folderService.moveFolder(any(), any(), any()))
                .thenThrow(new FolderNotFoundException(FOLDER_ID));

        mockMvc.perform(patch(MOVE_PATH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"parentId":null}
                                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FOLDER_001"));
    }
}
