package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.meeting.domain.MeetingParticipantRepository;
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
}
