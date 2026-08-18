package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(MockitoExtension.class)
class MeetingDetailServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @Mock
    private MemberReader memberReader;

    @InjectMocks
    private MeetingDetailService meetingDetailService;

    private static final Long PROJECT_ID = 1L;

    private Meeting meeting(Long meetingId) {
        Instant now = Instant.now();
        Meeting meeting = Meeting.create(PROJECT_ID, "킥오프", now.plusSeconds(3600), now);
        ReflectionTestUtils.setField(meeting, "id", meetingId);
        return meeting;
    }

    private void givenProjectMember(Long memberId) {
        given(projectMembershipReader.isMember(PROJECT_ID, memberId)).willReturn(true);
    }

    @Test
    @DisplayName("회의가 없으면 MeetingNotFoundException")
    void 회의_없음() {
        given(meetingRepository.findById(1L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> meetingDetailService.getDetail(1L, 10L))
                .isInstanceOf(MeetingNotFoundException.class);
    }

    @Test
    @DisplayName("요청자가 프로젝트 멤버가 아니면 NotProjectMemberException")
    void 프로젝트_멤버_아님() {
        Long meetingId = 1L;
        given(meetingRepository.findById(meetingId)).willReturn(Optional.of(meeting(meetingId)));

        assertThatThrownBy(() -> meetingDetailService.getDetail(meetingId, 999L))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("초대받지 않은 팀원도 상세를 볼 수 있다")
    void 초대받지_않은_팀원() {
        Long meetingId = 1L;
        given(meetingRepository.findById(meetingId)).willReturn(Optional.of(meeting(meetingId)));
        givenProjectMember(99L);
        given(meetingParticipantRepository.findByMeetingId(meetingId)).willReturn(
                List.of(MeetingParticipant.host(meetingId, 1L)));
        given(memberReader.profilesOf(Set.of(1L))).willReturn(
                Map.of(1L, new MemberProfile(1L, "김균호", "1@a.com", "url1")));

        MeetingDetailResult result = meetingDetailService.getDetail(meetingId, 99L);

        assertThat(result.participants()).extracting(MeetingDetailResult.Participant::memberId)
                .containsExactly(1L);
    }

    @Test
    @DisplayName("정상 조회면 SCHEDULED 상태와 참가자 이름을 포함한 결과를 반환한다")
    void 정상_조회() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId);
        given(meetingRepository.findById(meetingId)).willReturn(Optional.of(meeting));
        givenProjectMember(1L);
        given(meetingParticipantRepository.findByMeetingId(meetingId)).willReturn(List.of(
                MeetingParticipant.host(meetingId, 1L),
                MeetingParticipant.participant(meetingId, 2L)));
        given(memberReader.profilesOf(Set.of(1L, 2L))).willReturn(Map.of(
                1L, new MemberProfile(1L, "김균호", "1@a.com", "url1"),
                2L, new MemberProfile(2L, "이영희", "2@a.com", "url2")));

        MeetingDetailResult result = meetingDetailService.getDetail(meetingId, 1L);

        assertThat(result.id()).isEqualTo(meetingId);
        assertThat(result.projectId()).isEqualTo(1L);
        assertThat(result.title()).isEqualTo("킥오프");
        assertThat(result.status()).isEqualTo("SCHEDULED");
        assertThat(result.endedAt()).isNull();
        assertThat(result.hostId()).isEqualTo(1L);
        assertThat(result.hostName()).isEqualTo("김균호");
        assertThat(result.participants()).containsExactlyInAnyOrder(
                new MeetingDetailResult.Participant(1L, "김균호", ParticipantRole.HOST, "url1"),
                new MeetingDetailResult.Participant(2L, "이영희", ParticipantRole.PARTICIPANT, "url2"));
    }

    @Test
    @DisplayName("종료된 회의는 status=ENDED, endedAt이 채워진다")
    void 종료된_회의() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId);
        Instant endedAt = Instant.now();
        meeting.beginEnding(endedAt);
        meeting.end(endedAt);
        given(meetingRepository.findById(meetingId)).willReturn(Optional.of(meeting));
        givenProjectMember(1L);
        given(meetingParticipantRepository.findByMeetingId(meetingId)).willReturn(
                List.of(MeetingParticipant.host(meetingId, 1L)));
        given(memberReader.profilesOf(Set.of(1L))).willReturn(Map.of(1L, new MemberProfile(1L, "김균호", "1@a.com", "url1")));

        MeetingDetailResult result = meetingDetailService.getDetail(meetingId, 1L);

        assertThat(result.status()).isEqualTo("ENDED");
        assertThat(result.endedAt()).isEqualTo(endedAt);
    }

    @Test
    @DisplayName("종료 절차가 시작됐지만 완료되지 않은 회의는 status=ENDING")
    void 종료중인_회의() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId);
        meeting.beginEnding(Instant.now());
        given(meetingRepository.findById(meetingId)).willReturn(Optional.of(meeting));
        givenProjectMember(1L);
        given(meetingParticipantRepository.findByMeetingId(meetingId)).willReturn(
                List.of(MeetingParticipant.host(meetingId, 1L)));
        given(memberReader.profilesOf(Set.of(1L))).willReturn(Map.of(1L, new MemberProfile(1L, "김균호", "1@a.com", "url1")));

        MeetingDetailResult result = meetingDetailService.getDetail(meetingId, 1L);

        assertThat(result.status()).isEqualTo("ENDING");
    }

    @Test
    @DisplayName("취소된 회의는 status=CANCELED")
    void 취소된_회의() {
        Long meetingId = 1L;
        Meeting meeting = meeting(meetingId);
        meeting.cancel(Instant.now());
        given(meetingRepository.findById(meetingId)).willReturn(Optional.of(meeting));
        givenProjectMember(1L);
        given(meetingParticipantRepository.findByMeetingId(meetingId)).willReturn(
                List.of(MeetingParticipant.host(meetingId, 1L)));
        given(memberReader.profilesOf(Set.of(1L))).willReturn(Map.of(1L, new MemberProfile(1L, "김균호", "1@a.com", "url1")));

        MeetingDetailResult result = meetingDetailService.getDetail(meetingId, 1L);

        assertThat(result.status()).isEqualTo("CANCELED");
    }
}
