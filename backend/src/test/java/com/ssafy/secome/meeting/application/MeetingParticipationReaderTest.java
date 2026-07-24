package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.project.application.ProjectMembershipReader;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MeetingParticipationReaderTest {

    @Mock
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private MeetingParticipationReader meetingParticipationReader;

    @Test
    @DisplayName("참가자면 true를 반환한다")
    void 참가자() {
        given(meetingParticipantRepository.existsByMeetingIdAndMemberId(1L, 10L)).willReturn(true);

        assertThat(meetingParticipationReader.isParticipant(1L, 10L)).isTrue();
    }

    @Test
    @DisplayName("참가자가 아니면 false를 반환한다")
    void 참가자_아님() {
        given(meetingParticipantRepository.existsByMeetingIdAndMemberId(1L, 20L)).willReturn(false);

        assertThat(meetingParticipationReader.isParticipant(1L, 20L)).isFalse();
    }

    @Test
    @DisplayName("참가 안 했어도 그 회의가 속한 프로젝트의 멤버면 true를 반환한다")
    void 프로젝트_멤버() {
        Meeting meeting = Meeting.create(100L, "킥오프", Instant.now());
        given(meetingRepository.findById(1L)).willReturn(Optional.of(meeting));
        given(projectMembershipReader.isMember(100L, 30L)).willReturn(true);

        assertThat(meetingParticipationReader.isProjectMember(1L, 30L)).isTrue();
    }

    @Test
    @DisplayName("그 회의가 속한 프로젝트의 멤버가 아니면 false를 반환한다")
    void 프로젝트_멤버_아님() {
        Meeting meeting = Meeting.create(100L, "킥오프", Instant.now());
        given(meetingRepository.findById(1L)).willReturn(Optional.of(meeting));
        given(projectMembershipReader.isMember(100L, 40L)).willReturn(false);

        assertThat(meetingParticipationReader.isProjectMember(1L, 40L)).isFalse();
    }

    @Test
    @DisplayName("존재하지 않는 회의면 false를 반환한다")
    void 회의_없음() {
        given(meetingRepository.findById(999L)).willReturn(Optional.empty());

        assertThat(meetingParticipationReader.isProjectMember(999L, 1L)).isFalse();
    }
}
