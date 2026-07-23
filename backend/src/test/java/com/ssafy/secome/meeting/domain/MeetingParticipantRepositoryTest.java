package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class MeetingParticipantRepositoryTest {

    @Autowired
    private MeetingParticipantRepository meetingParticipantRepository;

    @Test
    @DisplayName("참가자를 저장하고 회의별로 조회한다")
    void 저장_후_회의별_조회() {
        meetingParticipantRepository.saveAll(List.of(
                MeetingParticipant.host(10L, 1L),
                MeetingParticipant.participant(10L, 2L),
                MeetingParticipant.participant(11L, 3L)));

        List<MeetingParticipant> found = meetingParticipantRepository.findByMeetingId(10L);

        assertThat(found)
                .extracting(MeetingParticipant::getMemberId, MeetingParticipant::getRole)
                .containsExactlyInAnyOrder(
                        tuple(1L, ParticipantRole.HOST),
                        tuple(2L, ParticipantRole.PARTICIPANT));
    }

    @Test
    @DisplayName("참가자로 등록되어 있으면 true")
    void 참가자_존재() {
        meetingParticipantRepository.save(MeetingParticipant.host(10L, 1L));

        assertThat(meetingParticipantRepository.existsByMeetingIdAndMemberId(10L, 1L)).isTrue();
    }

    @Test
    @DisplayName("참가자로 등록되어 있지 않으면 false")
    void 참가자_없음() {
        assertThat(meetingParticipantRepository.existsByMeetingIdAndMemberId(10L, 999L)).isFalse();
    }
}
