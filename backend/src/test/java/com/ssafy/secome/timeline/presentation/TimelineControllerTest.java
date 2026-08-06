package com.ssafy.secome.timeline.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ssafy.secome.project.application.ProjectNotFoundException;
import com.ssafy.secome.timeline.application.InvalidTimelinePeriodException;
import com.ssafy.secome.timeline.application.NotProjectMemberException;
import com.ssafy.secome.timeline.application.TimelineEntryResult;
import com.ssafy.secome.timeline.application.TimelineRegenerationInProgressException;
import com.ssafy.secome.timeline.application.TimelineRegenerationJobNotFoundException;
import com.ssafy.secome.timeline.application.TimelineRegenerationJobService;
import com.ssafy.secome.timeline.application.TimelineRegenerationResult;
import com.ssafy.secome.timeline.application.TimelineService;
import com.ssafy.secome.timeline.domain.EntryKind;
import com.ssafy.secome.timeline.domain.RegenerationStatus;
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

    @MockitoBean
    private TimelineRegenerationJobService timelineRegenerationJobService;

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

    // --- 재생성 -----------------------------------------------------------------

    @Test
    @DisplayName("재생성 요청은 기다리지 않고 202 와 jobId 를 돌려준다 — AI 가 20초~2분 걸린다")
    void 재생성_202() throws Exception {
        when(timelineRegenerationJobService.request(eq(1L), eq("2026-08-03"), any())).thenReturn(42L);

        mockMvc.perform(post("/projects/1/timeline/2026-08-03/regenerate").with(csrf()))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.jobId").value(42));
    }

    @Test
    @DisplayName("월요일이 아닌 날짜면 400 TIMELINE_004 — 500 이 나가면 안 된다")
    void 재생성_400() throws Exception {
        when(timelineRegenerationJobService.request(eq(1L), eq("2026-08-05"), any()))
                .thenThrow(new InvalidTimelinePeriodException("2026-08-05", new IllegalArgumentException()));

        mockMvc.perform(post("/projects/1/timeline/2026-08-05/regenerate").with(csrf()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TIMELINE_004"));
    }

    @Test
    @DisplayName("이미 도는 중이면 409 TIMELINE_005 — 더블클릭으로 gpt-5 를 두 번 부르지 않는다")
    void 재생성_409() throws Exception {
        when(timelineRegenerationJobService.request(eq(1L), eq("2026-08-03"), any()))
                .thenThrow(new TimelineRegenerationInProgressException(1L, LocalDate.of(2026, 8, 3)));

        mockMvc.perform(post("/projects/1/timeline/2026-08-03/regenerate").with(csrf()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("TIMELINE_005"));
    }

    @Test
    @DisplayName("폴링은 상태와 실패 사유를 준다 — 만들어진 항목은 여기 실리지 않는다")
    void 재생성_상태조회() throws Exception {
        when(timelineRegenerationJobService.get(eq(1L), eq(42L), any())).thenReturn(
                new TimelineRegenerationResult(42L, LocalDate.of(2026, 8, 3),
                        RegenerationStatus.FAILED, "그 주에는 회의록이 없습니다.",
                        Instant.parse("2026-08-10T00:05:00Z")));

        mockMvc.perform(get("/projects/1/timeline/regenerations/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FAILED"))
                .andExpect(jsonPath("$.periodStart").value("2026-08-03"))
                .andExpect(jsonPath("$.failureReason").value("그 주에는 회의록이 없습니다."))
                .andExpect(jsonPath("$.body").doesNotExist());
    }

    @Test
    @DisplayName("없는 잡을 물으면 404 TIMELINE_006")
    void 재생성_상태조회_404() throws Exception {
        when(timelineRegenerationJobService.get(eq(1L), eq(99L), any()))
                .thenThrow(new TimelineRegenerationJobNotFoundException(99L));

        mockMvc.perform(get("/projects/1/timeline/regenerations/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TIMELINE_006"));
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
