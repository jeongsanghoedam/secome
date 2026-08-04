package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.FolderDeletionService;
import com.ssafy.secome.folder.application.FolderNotFoundException;
import com.ssafy.secome.folder.application.NotProjectMemberException;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(FolderDeleteController.class)
@AutoConfigureMockMvc(addFilters = false)
class FolderDeleteControllerTest {

    private static final UUID FOLDER_ID = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
    private static final String PATH = "/folders/aaaaaaaa-0000-0000-0000-000000000000";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FolderDeletionService folderDeletionService;

    @Test
    @DisplayName("삭제 정상이면 204 와 빈 본문을 반환한다")
    void 삭제_204() throws Exception {
        mockMvc.perform(delete(PATH))
                .andExpect(status().isNoContent());

        verify(folderDeletionService).deleteFolder(eq(FOLDER_ID), any());
    }

    @Test
    @DisplayName("없는 폴더를 지우면 404 FOLDER_001")
    void 삭제_폴더_없음_404() throws Exception {
        doThrow(new FolderNotFoundException(FOLDER_ID))
                .when(folderDeletionService).deleteFolder(any(), any());

        mockMvc.perform(delete(PATH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("FOLDER_001"));
    }

    @Test
    @DisplayName("멤버가 아니면 삭제도 403 FOLDER_002")
    void 삭제_멤버_아님_403() throws Exception {
        doThrow(new NotProjectMemberException(1L, 99L))
                .when(folderDeletionService).deleteFolder(any(), any());

        mockMvc.perform(delete(PATH))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FOLDER_002"));
    }
}
