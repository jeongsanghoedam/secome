package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MeetingTest {

    private Session session(int durationMinutes) {
        return Session.create("주제", durationMinutes, List.of("목표"));
    }

    @Test
    @DisplayName("endAt 은 startAt 에 세션 소요시간 합을 더한 값이다")
    void endAt_계산() {
        Instant startAt = Instant.parse("2026-07-21T14:00:00Z");

        Meeting meeting = Meeting.create(1L, "킥오프", startAt, List.of(session(20), session(30)));

        assertThat(meeting.getEndAt()).isEqualTo(Instant.parse("2026-07-21T14:50:00Z"));
    }

    @Test
    @DisplayName("세션이 비면 예외")
    void 빈_세션() {
        assertThatThrownBy(() -> Meeting.create(1L, "제목", Instant.now(), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "              "})
    @DisplayName("제목이 비면 예외")
    void 빈_제목(String title) {
        assertThatThrownBy(() -> Meeting.create(1L, title, Instant.now(), List.of(session(10))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("호스트와 참가자를 추가하면 역할이 구분되어 담긴다")
    void 호스트_참가자_추가() {
        Meeting meeting = Meeting.create(1L, "킥오프", Instant.now(), List.of(session(10)));

        meeting.addHost(1L);
        meeting.addParticipant(2L);

        assertThat(meeting.getParticipants())
                .extracting(MeetingParticipant::getMemberId, MeetingParticipant::getRole)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(1L, ParticipantRole.HOST),
                        org.assertj.core.groups.Tuple.tuple(2L, ParticipantRole.PARTICIPANT));
    }

    @Test
    @DisplayName("초대된 참가자는 findParticipant 로 찾을 수 있다")
    void findParticipant_초대됨() {
        Meeting meeting = Meeting.create(1L, "킥오프", Instant.now(), List.of(session(10)));
        meeting.addHost(1L);
        meeting.addParticipant(2L);

        Optional<MeetingParticipant> found = meeting.findParticipant(2L);

        assertThat(found).isPresent();
        assertThat(found.get().getRole()).isEqualTo(ParticipantRole.PARTICIPANT);
    }

    @Test
    @DisplayName("초대 안 된 사용자는 findParticipant 가 빈 값이다")
    void findParticipant_초대안됨() {
        Meeting meeting = Meeting.create(1L, "킥오프", Instant.now(), List.of(session(10)));
        meeting.addHost(1L);

        assertThat(meeting.findParticipant(999L)).isEmpty();
    }

    @Test
    @DisplayName("endAt 이전이면 종료되지 않음")
    void hasEnded_종료전() {
        Instant startAt = Instant.parse("2026-07-21T14:00:00Z");
        Meeting meeting = Meeting.create(1L, "킥오프", startAt, List.of(session(30)));

        assertThat(meeting.hasEnded(startAt.plus(Duration.ofMinutes(10)))).isFalse();
    }

    @Test
    @DisplayName("endAt 정각이면 종료된 것으로 본다(경계 포함)")
    void hasEnded_경계포함() {
        Instant startAt = Instant.parse("2026-07-21T14:00:00Z");
        Meeting meeting = Meeting.create(1L, "킥오프", startAt, List.of(session(30)));

        assertThat(meeting.hasEnded(meeting.getEndAt())).isTrue();
    }

    @Test
    @DisplayName("endAt 이후면 종료됨")
    void hasEnded_종료후() {
        Instant startAt = Instant.parse("2026-07-21T14:00:00Z");
        Meeting meeting = Meeting.create(1L, "킥오프", startAt, List.of(session(30)));

        assertThat(meeting.hasEnded(meeting.getEndAt().plus(Duration.ofMinutes(1)))).isTrue();
    }
}
