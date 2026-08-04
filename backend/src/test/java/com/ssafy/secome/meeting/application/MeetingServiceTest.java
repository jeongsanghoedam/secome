package com.ssafy.secome.meeting.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.SessionRepository;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MeetingServiceTest {

    private static final Instant START_AT = Instant.parse("2026-08-01T10:00:00Z");

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private SessionRepository sessionRepository;

    @Mock
    private MemberReader memberReader;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private MeetingService meetingService;

    private Meeting meeting(Long meetingId, String title) {
        Meeting meeting = Meeting.create(1L, title, START_AT, START_AT);
        ReflectionTestUtils.setField(meeting, "id", meetingId);
        return meeting;
    }

    private Meeting ended(Long meetingId, String title) {
        return endedAt(meetingId, title, START_AT);
    }

    private Meeting endedAt(Long meetingId, String title, Instant endedAt) {
        Meeting meeting = meeting(meetingId, title);
        meeting.beginEnding(START_AT);
        meeting.end(endedAt);
        return meeting;
    }

    private Meeting canceled(Long meetingId, String title) {
        Meeting meeting = meeting(meetingId, title);
        meeting.cancel(START_AT);
        return meeting;
    }

    @Test
    @DisplayName("요청자가 프로젝트 멤버가 아니면 목록을 조회할 수 없다")
    void 비멤버_조회_불가() {
        given(projectMembershipReader.isMember(1L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingService.list(1L, 99L))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("종료·취소된 회의는 목록에서 제외한다")
    void 종료_취소_회의_제외() {
        given(projectMembershipReader.isMember(1L, 1L)).willReturn(true);
        given(meetingRepository.findByProjectId(1L)).willReturn(List.of(
                meeting(1L, "예정된 회의"),
                ended(2L, "종료된 회의"),
                canceled(3L, "취소된 회의")));
        // 남은 회의의 id 만으로 조회해야 한다 — 제외된 2·3 이 섞이면 이 스텁이 안 맞아 테스트가 깨진다.
        given(meetingParticipantRepository.findByMeetingIdIn(List.of(1L))).willReturn(List.of());
        given(sessionRepository.findByMeetingIdIn(List.of(1L))).willReturn(List.of());
        given(memberReader.namesOf(Set.of())).willReturn(Map.of());

        List<MeetingSummary> result = meetingService.list(1L, 1L);

        assertThat(result).extracting(MeetingSummary::title).containsExactly("예정된 회의");
    }

    @Test
    @DisplayName("남는 회의가 없으면 참가자·세션을 조회하지 않고 빈 목록을 준다")
    void 전부_제외되면_빈_목록() {
        given(projectMembershipReader.isMember(1L, 1L)).willReturn(true);
        given(meetingRepository.findByProjectId(1L))
                .willReturn(List.of(ended(1L, "종료된 회의"), canceled(2L, "취소된 회의")));

        assertThat(meetingService.list(1L, 1L)).isEmpty();
    }

    @Test
    @DisplayName("종료 목록은 종료된 회의만 최근에 끝난 순서로 준다")
    void 종료_목록_정렬() {
        given(projectMembershipReader.isMember(1L, 1L)).willReturn(true);
        given(meetingRepository.findByProjectId(1L)).willReturn(List.of(
                meeting(1L, "예정된 회의"),
                endedAt(2L, "먼저 끝난 회의", START_AT.plusSeconds(60)),
                endedAt(3L, "나중에 끝난 회의", START_AT.plusSeconds(120)),
                canceled(4L, "취소된 회의")));
        // 정렬(최근 종료 우선)이 조립 전에 끝나야 한다 — id 순서가 그 증거다.
        given(meetingParticipantRepository.findByMeetingIdIn(List.of(3L, 2L))).willReturn(List.of());
        given(sessionRepository.findByMeetingIdIn(List.of(3L, 2L))).willReturn(List.of());
        given(memberReader.namesOf(Set.of())).willReturn(Map.of());

        List<MeetingSummary> result = meetingService.listEnded(1L, 1L);

        assertThat(result).extracting(MeetingSummary::title)
                .containsExactly("나중에 끝난 회의", "먼저 끝난 회의");
        assertThat(result.getFirst().endedAt()).isEqualTo(START_AT.plusSeconds(120));
    }

    @Test
    @DisplayName("요청자가 프로젝트 멤버가 아니면 종료 목록도 조회할 수 없다")
    void 종료_목록_비멤버_불가() {
        given(projectMembershipReader.isMember(1L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingService.listEnded(1L, 99L))
                .isInstanceOf(NotProjectMemberException.class);
    }
}
