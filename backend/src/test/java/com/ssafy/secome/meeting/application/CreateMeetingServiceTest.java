package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.application.CreateMeetingCommand.SessionCommand;
import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipant;
import com.ssafy.secome.meeting.domain.MeetingRepository;
import com.ssafy.secome.meeting.domain.ParticipantRole;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CreateMeetingServiceTest {

    @Mock
    private MeetingRepository meetingRepository;

    @Mock
    private TeamMembershipReader teamMembershipReader;

    @InjectMocks
    private CreateMeetingService createMeetingService;

    private CreateMeetingCommand command(Long teamId, Long hostId, Set<Long> participants) {
        return new CreateMeetingCommand(
                teamId, hostId, "킥오프", Instant.parse("2026-07-21T14:00:00Z"),
                participants,
                List.of(new SessionCommand("주제", 20, List.of("목표"))));
    }

    @Test
    @DisplayName("호스트가 팀 멤버가 아니면 예외")
    void 호스트_비멤버() {
        when(teamMembershipReader.isMember(1L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> createMeetingService.create(command(1L, 1L, Set.of(2L))))
                .isInstanceOf(NotTeamMemberException.class);
    }

    @Test
    @DisplayName("참가자 중 팀 멤버가 아닌 사람이 있으면 예외")
    void 참가자_비멤버() {
        when(teamMembershipReader.isMember(1L, 1L)).thenReturn(true);
        when(teamMembershipReader.isMember(1L, 2L)).thenReturn(false);

        assertThatThrownBy(() -> createMeetingService.create(command(1L, 1L, Set.of(2L))))
                .isInstanceOf(NotTeamMemberException.class);
    }

    @Test
    @DisplayName("초대 목록에 호스트만 있으면 참가자가 없어 예외")
    void 호스트만_초대하면_예외() {
        when(teamMembershipReader.isMember(1L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> createMeetingService.create(command(1L, 1L, Set.of(1L))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("초대 목록에 호스트가 섞여 있어도 호스트로만 담고 나머지는 참가자로 담는다")
    void 정상_생성() {
        when(teamMembershipReader.isMember(eq(1L), anyLong())).thenReturn(true);
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(inv -> inv.getArgument(0));

        Meeting meeting = createMeetingService.create(
                command(1L, 1L, new LinkedHashSet<>(List.of(1L, 2L, 3L))));

        assertThat(meeting.getParticipants())
                .extracting(MeetingParticipant::getMemberId, MeetingParticipant::getRole)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1L, ParticipantRole.HOST),
                        org.assertj.core.groups.Tuple.tuple(2L, ParticipantRole.PARTICIPANT),
                        org.assertj.core.groups.Tuple.tuple(3L, ParticipantRole.PARTICIPANT));
    }
}
