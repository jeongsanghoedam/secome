package com.ssafy.secome.meeting.application;

import com.ssafy.secome.project.application.ProjectMembershipReader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.ssafy.secome.meeting.domain.Meeting;
import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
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
    private MeetingParticipantRepository meetingParticipantRepository;

    @Mock
    private ProjectMembershipReader projectMembershipReader;

    @InjectMocks
    private CreateMeetingService createMeetingService;

    private CreateMeetingCommand command(Long projectId, Long hostId, Set<Long> participants) {
        return new CreateMeetingCommand(
                projectId, hostId, "킥오프", Instant.parse("2026-07-21T14:00:00Z"),
                participants);
    }

    @Test
    @DisplayName("호스트가 프로젝트 멤버가 아니면 예외")
    void 호스트_비멤버() {
        when(projectMembershipReader.isMember(1L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> createMeetingService.create(command(1L, 1L, Set.of(2L))))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("참가자 중 프로젝트 멤버가 아닌 사람이 있으면 예외")
    void 참가자_비멤버() {
        when(projectMembershipReader.isMember(1L, 1L)).thenReturn(true);
        when(projectMembershipReader.isMember(1L, 2L)).thenReturn(false);

        assertThatThrownBy(() -> createMeetingService.create(command(1L, 1L, Set.of(2L))))
                .isInstanceOf(NotProjectMemberException.class);
    }

    @Test
    @DisplayName("초대 목록에 호스트만 있으면 참가자가 없어 예외")
    void 호스트만_초대하면_예외() {
        when(projectMembershipReader.isMember(1L, 1L)).thenReturn(true);

        assertThatThrownBy(() -> createMeetingService.create(command(1L, 1L, Set.of(1L))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("초대 목록에 호스트가 섞여 있어도 호스트로만 담고 나머지는 참가자로 담는다")
    void 정상_생성() {
        when(projectMembershipReader.isMember(eq(1L), anyLong())).thenReturn(true);
        when(meetingRepository.save(any(Meeting.class))).thenAnswer(inv -> inv.getArgument(0));
        when(meetingParticipantRepository.saveAll(any())).thenAnswer(inv -> List.copyOf(inv.getArgument(0)));

        CreatedMeeting created = createMeetingService.create(
                command(1L, 1L, new LinkedHashSet<>(List.of(1L, 2L, 3L))));

        assertThat(created.participants())
                .extracting(CreatedMeeting.Participant::memberId, CreatedMeeting.Participant::role)
                .containsExactly(
                        tuple(1L, ParticipantRole.HOST),
                        tuple(2L, ParticipantRole.PARTICIPANT),
                        tuple(3L, ParticipantRole.PARTICIPANT));
    }
}
