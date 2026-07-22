package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MeetingServiceTest {

    @Mock
    private TeamMembershipReader teamMembershipReader;

    @InjectMocks
    private MeetingService meetingService;

    @Test
    @DisplayName("요청자가 팀 멤버가 아니면 목록을 조회할 수 없다")
    void 비멤버_조회_불가() {
        given(teamMembershipReader.isMember(1L, 99L)).willReturn(false);

        assertThatThrownBy(() -> meetingService.list(1L, 99L))
                .isInstanceOf(NotTeamMemberException.class);
    }
}
