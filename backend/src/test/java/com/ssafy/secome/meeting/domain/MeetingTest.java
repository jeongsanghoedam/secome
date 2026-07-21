package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MeetingTest {

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "              "})
    @DisplayName("제목이 비면 예외")
    void 빈_제목(String title) {
        assertThatThrownBy(() -> Meeting.create(1L, title, Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("호스트와 참가자를 추가하면 역할이 구분되어 담긴다")
    void 호스트_참가자_추가() {
        Meeting meeting = Meeting.create(1L, "킥오프", Instant.now());

        meeting.addHost(1L);
        meeting.addParticipant(2L);

        assertThat(meeting.getParticipants())
                .extracting(MeetingParticipant::getMemberId, MeetingParticipant::getRole)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1L, ParticipantRole.HOST),
                        org.assertj.core.groups.Tuple.tuple(2L, ParticipantRole.PARTICIPANT));
    }
}
