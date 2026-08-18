package com.ssafy.secome.graph.presentation;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.graph.application.GraphEdgeType;
import com.ssafy.secome.graph.application.GraphLink;
import com.ssafy.secome.graph.application.GraphNode;
import com.ssafy.secome.graph.application.GraphNodeType;
import com.ssafy.secome.graph.application.GraphResult;
import com.ssafy.secome.graph.application.GraphService;
import com.ssafy.secome.graph.application.NotProjectMemberException;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(GraphController.class)
@AutoConfigureMockMvc(addFilters = false)
class GraphControllerTest {

    private static final String DOC_NODE_ID = "doc:aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private GraphService graphService;

    @Test
    @DisplayName("GET 정상이면 200 과 nodes/links 를 반환한다")
    void 조회_200() throws Exception {
        when(graphService.getGraph(eq(1L), any())).thenReturn(new GraphResult(
                List.of(new GraphNode(DOC_NODE_ID, GraphNodeType.DOCUMENT, "API 명세",
                        DocumentCategory.SPECIFICATION, null,
                        "aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa", 1)),
                List.of(new GraphLink(DOC_NODE_ID, "folder:22222222-2222-2222-2222-222222222222",
                        GraphEdgeType.HIERARCHY, 3.0))));

        mockMvc.perform(get("/projects/1/graph"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nodes[0].id").value(DOC_NODE_ID))
                .andExpect(jsonPath("$.nodes[0].type").value("DOCUMENT"))
                .andExpect(jsonPath("$.nodes[0].category").value("SPECIFICATION"))
                .andExpect(jsonPath("$.nodes[0].degree").value(1))
                .andExpect(jsonPath("$.links[0].type").value("HIERARCHY"))
                .andExpect(jsonPath("$.links[0].weight").value(3.0));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 GRAPH_001")
    void 조회_403() throws Exception {
        when(graphService.getGraph(eq(1L), any()))
                .thenThrow(new NotProjectMemberException(1L, 10L));

        mockMvc.perform(get("/projects/1/graph"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("GRAPH_001"));
    }
}
