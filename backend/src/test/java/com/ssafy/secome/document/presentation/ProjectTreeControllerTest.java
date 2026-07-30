package com.ssafy.secome.document.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.application.NotProjectMemberException;
import com.ssafy.secome.document.application.ProjectTreeResult;
import com.ssafy.secome.document.application.ProjectTreeService;
import com.ssafy.secome.project.application.ProjectNotFoundException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProjectTreeController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProjectTreeControllerTest {

    private static final UUID PLANNING = UUID.fromString("aaaaaaaa-0000-0000-0000-000000000000");
    private static final UUID MVP = UUID.fromString("bbbbbbbb-0000-0000-0000-000000000000");
    private static final UUID SPEC_DOC = UUID.fromString("cccccccc-0000-0000-0000-000000000000");

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectTreeService projectTreeService;

    @Test
    @DisplayName("200 과 폴더·문서가 섞여 재귀로 중첩된 JSON 을 반환한다")
    void 트리_조회_200() throws Exception {
        ProjectTreeResult document =
                new ProjectTreeResult("DOCUMENT", SPEC_DOC, "요구사항 명세서", MVP, List.of());
        ProjectTreeResult mvp =
                new ProjectTreeResult("FOLDER", MVP, "MVP", PLANNING, List.of(document));
        when(projectTreeService.getProjectTree(any(), any()))
                .thenReturn(List.of(new ProjectTreeResult("FOLDER", PLANNING, "기획", null, List.of(mvp))));

        mockMvc.perform(get("/projects/1/tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("FOLDER"))
                .andExpect(jsonPath("$[0].id").value(PLANNING.toString()))
                .andExpect(jsonPath("$[0].title").value("기획"))
                .andExpect(jsonPath("$[0].folderId").doesNotExist())
                .andExpect(jsonPath("$[0].children[0].type").value("FOLDER"))
                .andExpect(jsonPath("$[0].children[0].title").value("MVP"))
                .andExpect(jsonPath("$[0].children[0].folderId").value(PLANNING.toString()))
                .andExpect(jsonPath("$[0].children[0].children[0].type").value("DOCUMENT"))
                .andExpect(jsonPath("$[0].children[0].children[0].id").value(SPEC_DOC.toString()))
                .andExpect(jsonPath("$[0].children[0].children[0].children").isEmpty());

        verify(projectTreeService).getProjectTree(eq(1L), any());
    }

    @Test
    @DisplayName("비어 있으면 200 과 빈 배열")
    void 트리_조회_빈결과_200() throws Exception {
        when(projectTreeService.getProjectTree(any(), any())).thenReturn(List.of());

        mockMvc.perform(get("/projects/1/tree"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 DOC_004")
    void 트리_조회_멤버_아님_403() throws Exception {
        when(projectTreeService.getProjectTree(any(), any()))
                .thenThrow(new NotProjectMemberException(1L, 99L));

        mockMvc.perform(get("/projects/1/tree"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("DOC_004"));
    }

    @Test
    @DisplayName("프로젝트가 없으면 404 PROJECT_007")
    void 트리_조회_프로젝트_없음_404() throws Exception {
        when(projectTreeService.getProjectTree(any(), any()))
                .thenThrow(new ProjectNotFoundException(999L));

        mockMvc.perform(get("/projects/999/tree"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }
}
