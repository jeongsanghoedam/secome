package com.ssafy.secome.timeline.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.timeline.application.NotProjectMemberException;
import com.ssafy.secome.timeline.application.TimelineEntryResult;
import com.ssafy.secome.timeline.application.TimelineService;
import com.ssafy.secome.timeline.domain.EntryKind;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(TimelineController.class)
@AutoConfigureMockMvc(addFilters = false)
class TimelineControllerTest {

    private static final String DOCUMENT_ID = "3f2a1c9e-1111-2222-3333-444455556666";
    private static final String ACTUAL_BODY = "{\"headline\":\"반품 30일·검수 후 환불 확정\","
            + "\"decisions\":[{\"text\":\"반품 기한은 30일\"}],"
            + "\"changedDocs\":[{\"title\":\"쇼핑몰 요구사항 명세서\",\"summary\":\"반품 정책 반영\"}],"
            + "\"openIssues\":[],\"resolved\":[],\"forecasts\":[],\"forecastReview\":[]}";
    private static final String ACTUAL_LINKS = "{\"meetings\":[{\"id\":15,"
            + "\"title\":\"3차 회의 (운영 정책 변경 및 관련 문서 갱신)\"}],"
            + "\"documents\":[{\"id\":\"" + DOCUMENT_ID + "\",\"title\":\"쇼핑몰 요구사항 명세서\"}]}";
    private static final String FORECAST_BODY =
            "{\"forecasts\":[{\"text\":\"결제 연동 마무리\",\"horizon\":\"NEXT\"}]}";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TimelineService timelineService;

    @Test
    @DisplayName("GET 정상이면 200 과 최신 구간부터의 entries 를 반환한다")
    void 조회_200() throws Exception {
        when(timelineService.getTimeline(eq(1L), any()))
                .thenReturn(List.of(forecastResult(), actualResult()));

        mockMvc.perform(get("/projects/1/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries.length()").value(2))
                .andExpect(jsonPath("$.entries[0].periodStart").value("2026-08-10"))
                .andExpect(jsonPath("$.entries[1].periodStart").value("2026-08-03"))
                .andExpect(jsonPath("$.entries[1].kind").value("ACTUAL"))
                .andExpect(jsonPath("$.entries[1].headline").value("반품 30일·검수 후 환불 확정"))
                .andExpect(jsonPath("$.entries[1].meetingCount").value(1))
                .andExpect(jsonPath("$.entries[1].decisionCount").value(8))
                .andExpect(jsonPath("$.entries[1].appliedRevisionCount").value(4))
                .andExpect(jsonPath("$.entries[1].openIssueCount").value(4))
                .andExpect(jsonPath("$.entries[1].resolvedCount").value(0))
                .andExpect(jsonPath("$.entries[1].generatedAt").value("2026-08-10T00:05:00Z"));
    }

    @Test
    @DisplayName("body 는 이스케이프된 문자열이 아니라 JSON 객체로 나간다 — 프론트가 다시 파싱하지 않는다")
    void 본문은_JSON_객체로_나간다() throws Exception {
        when(timelineService.getTimeline(eq(1L), any())).thenReturn(List.of(actualResult()));

        String json = mockMvc.perform(get("/projects/1/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].body").isMap())
                .andExpect(jsonPath("$.entries[0].body.headline").value("반품 30일·검수 후 환불 확정"))
                .andExpect(jsonPath("$.entries[0].body.decisions").isArray())
                .andExpect(jsonPath("$.entries[0].body.decisions[0].text").value("반품 기한은 30일"))
                .andExpect(jsonPath("$.entries[0].body.forecastReview").isArray())
                .andReturn().getResponse().getContentAsString();

        // jsonPath 만으로는 문자열로 새어 나간 경우를 못 잡는다 — 원문에서 따옴표를 직접 본다
        assertThat(json).contains("\"body\":{").doesNotContain("\"body\":\"");
    }

    @Test
    @DisplayName("links 도 JSON 객체로 나간다 — 회의 ID 는 숫자, 문서 ID 는 UUID 문자열")
    void 근거_링크는_JSON_객체로_나간다() throws Exception {
        when(timelineService.getTimeline(eq(1L), any())).thenReturn(List.of(actualResult()));

        String json = mockMvc.perform(get("/projects/1/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].links").isMap())
                .andExpect(jsonPath("$.entries[0].links.meetings[0].id").value(15))
                .andExpect(jsonPath("$.entries[0].links.meetings[0].title")
                        .value("3차 회의 (운영 정책 변경 및 관련 문서 갱신)"))
                .andExpect(jsonPath("$.entries[0].links.documents[0].id").value(DOCUMENT_ID))
                .andReturn().getResponse().getContentAsString();

        assertThat(json).contains("\"links\":{").doesNotContain("\"links\":\"");
    }

    @Test
    @DisplayName("links.documents[].title 은 body.changedDocs[].title 과 글자까지 같다 — 화면이 제목으로 맞춰 링크를 건다")
    void 문서_링크의_제목은_본문의_제목과_같다() throws Exception {
        when(timelineService.getTimeline(eq(1L), any())).thenReturn(List.of(actualResult()));

        mockMvc.perform(get("/projects/1/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].body.changedDocs[0].title")
                        .value("쇼핑몰 요구사항 명세서"))
                .andExpect(jsonPath("$.entries[0].links.documents[0].title")
                        .value("쇼핑몰 요구사항 명세서"));
    }

    @Test
    @DisplayName("FORECAST 칸은 제안만 담고 숫자가 전부 0, 근거 링크도 없다 — 아직 셀 것이 일어나지 않았다")
    void 제안_칸() throws Exception {
        when(timelineService.getTimeline(eq(1L), any())).thenReturn(List.of(forecastResult()));

        mockMvc.perform(get("/projects/1/timeline"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].kind").value("FORECAST"))
                .andExpect(jsonPath("$.entries[0].body.forecasts[0].horizon").value("NEXT"))
                .andExpect(jsonPath("$.entries[0].body.decisions").doesNotExist())
                .andExpect(jsonPath("$.entries[0].links").value((Object) null))
                .andExpect(jsonPath("$.entries[0].meetingCount").value(0))
                .andExpect(jsonPath("$.entries[0].decisionCount").value(0))
                .andExpect(jsonPath("$.entries[0].appliedRevisionCount").value(0))
                .andExpect(jsonPath("$.entries[0].openIssueCount").value(0))
                .andExpect(jsonPath("$.entries[0].resolvedCount").value(0));
    }

    @Test
    @DisplayName("프로젝트 멤버가 아니면 403 TIMELINE_001")
    void 조회_403() throws Exception {
        when(timelineService.getTimeline(eq(1L), any()))
                .thenThrow(new NotProjectMemberException(1L, 10L));

        mockMvc.perform(get("/projects/1/timeline"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TIMELINE_001"));
    }

    @Test
    @DisplayName("없는 프로젝트면 404 PROJECT_007")
    void 조회_404() throws Exception {
        when(timelineService.getTimeline(eq(1L), any()))
                .thenThrow(new ProjectNotFoundException(1L));

        mockMvc.perform(get("/projects/1/timeline"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PROJECT_007"));
    }

    private static TimelineEntryResult actualResult() {
        return new TimelineEntryResult(
                LocalDate.of(2026, 8, 3), EntryKind.ACTUAL, "반품 30일·검수 후 환불 확정",
                1, 8, 4, 4, 0, Instant.parse("2026-08-10T00:05:00Z"), ACTUAL_BODY, ACTUAL_LINKS);
    }

    private static TimelineEntryResult forecastResult() {
        return new TimelineEntryResult(
                LocalDate.of(2026, 8, 10), EntryKind.FORECAST, "결제 연동 마무리 제안",
                0, 0, 0, 0, 0, Instant.parse("2026-08-10T00:05:00Z"), FORECAST_BODY, null);
    }
}
