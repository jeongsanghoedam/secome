package com.ssafy.secome.project.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.project.application.MyProjectResult;
import com.ssafy.secome.project.application.ProjectCreationService;
import com.ssafy.secome.project.application.ProjectQueryService;
import com.ssafy.secome.project.domain.ProjectRole;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(ProjectController.class)
@AutoConfigureMockMvc(addFilters = false)
class ProjectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ProjectCreationService projectCreationService;

    @MockitoBean
    private ProjectQueryService projectQueryService;

    @Test
    @DisplayName("GET /me 는 200 과 내 프로젝트 목록을 반환한다")
    void 목록_조회_200() throws Exception {
        when(projectQueryService.findMyProjects(any())).thenReturn(List.of(
                new MyProjectResult(1L, "정상회담 MVP", ProjectRole.LEADER)
        ));

        mockMvc.perform(get("/projects/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].projectId").value(1))
                .andExpect(jsonPath("$[0].projectName").value("정상회담 MVP"))
                .andExpect(jsonPath("$[0].role").value("LEADER"));
    }

    @Test
    @DisplayName("GET /me 는 소속된 프로젝트가 없으면 200 과 빈 배열을 반환한다")
    void 목록_조회_빈결과_200() throws Exception {
        when(projectQueryService.findMyProjects(any())).thenReturn(List.of());

        mockMvc.perform(get("/projects/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
