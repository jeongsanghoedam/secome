package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

@DataJpaTest
class MeetingRepositoryTest {

    @Autowired
    private MeetingRepository meetingRepository;

    @Test
    @DisplayName("회의를 세션·참가자와 함께 저장하고 그대로 다시 읽는다")
    void 저장_후_조회() {
        Meeting meeting = Meeting.create(1L, "킥오프",
                Instant.parse("2026-07-21T14:00:00Z"),
                List.of(Session.create("주제1", 20, List.of("목표1")),
                        Session.create("주제2", 30, List.of("목표2"))));
        meeting.addHost(1L);
        meeting.addParticipant(2L);

        Long savedId = meetingRepository.saveAndFlush(meeting).getId();
        meetingRepository.flush();

        Meeting found = meetingRepository.findById(savedId).orElseThrow();
        assertThat(found.getEndAt()).isEqualTo(Instant.parse("2026-07-21T14:50:00Z"));
        assertThat(found.getSessions()).extracting(Session::getTopic)
                .containsExactly("주제1", "주제2");
        assertThat(found.getParticipants())
                .extracting(MeetingParticipant::getMemberId, MeetingParticipant::getRole)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1L, ParticipantRole.HOST),
                        org.assertj.core.groups.Tuple.tuple(2L, ParticipantRole.PARTICIPANT));
    }

    @Test
    @DisplayName("findByIdWithParticipants 는 participants 가 초기화된 채로 반환한다")
    void participants_fetch_join_조회() {
        Meeting meeting = Meeting.create(1L, "킥오프",
                Instant.parse("2026-07-21T14:00:00Z"),
                List.of(Session.create("주제", 20, List.of("목표"))));
        meeting.addHost(1L);
        meeting.addParticipant(2L);
        Long savedId = meetingRepository.saveAndFlush(meeting).getId();

        Meeting found = meetingRepository.findByIdWithParticipants(savedId).orElseThrow();

        assertThat(found.getParticipants())
                .extracting(MeetingParticipant::getMemberId, MeetingParticipant::getRole)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1L, ParticipantRole.HOST),
                        org.assertj.core.groups.Tuple.tuple(2L, ParticipantRole.PARTICIPANT));
    }

    @Test
    @DisplayName("findByIdWithParticipants 는 존재하지 않는 id 면 빈 값이다")
    void 없는_회의_조회() {
        assertThat(meetingRepository.findByIdWithParticipants(999L)).isEmpty();
    }
}
