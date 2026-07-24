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
    @DisplayName("생성 직후에는 진행 중도 종료도 아니다")
    void 생성_직후_상태() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());

        assertThat(meeting.isEnding()).isFalse();
        assertThat(meeting.isEnded()).isFalse();
        assertThat(meeting.isJoinClosed()).isFalse();
    }

    @Test
    @DisplayName("beginEnding 이후에는 진행 중이고, 입장은 막히지만 아직 종료는 아니다")
    void beginEnding_이후_상태() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());

        meeting.beginEnding(Instant.now());

        assertThat(meeting.isEnding()).isTrue();
        assertThat(meeting.isEnded()).isFalse();
        assertThat(meeting.isJoinClosed()).isTrue();
    }

    @Test
    @DisplayName("beginEnding 이후 end까지 호출하면 완전히 종료된다")
    void end_이후_상태() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());
        meeting.beginEnding(Instant.now());

        meeting.end(Instant.now());

        assertThat(meeting.isEnding()).isFalse();
        assertThat(meeting.isEnded()).isTrue();
        assertThat(meeting.isJoinClosed()).isTrue();
    }

    @Test
    @DisplayName("이미 beginEnding된 회의에 다시 beginEnding을 호출하면 예외")
    void 중복_beginEnding() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());
        meeting.beginEnding(Instant.now());

        assertThatThrownBy(() -> meeting.beginEnding(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("이미 종료된 회의에 다시 beginEnding을 호출하면 예외")
    void 종료된_회의에_beginEnding() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());
        meeting.beginEnding(Instant.now());
        meeting.end(Instant.now());

        assertThatThrownBy(() -> meeting.beginEnding(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("beginEnding 없이 end를 호출하면 예외")
    void beginEnding_없이_end() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());

        assertThatThrownBy(() -> meeting.end(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("종료 시작 시각과 종료 완료 시각을 각각 기록한다")
    void 종료_시각_기록() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());
        Instant startedAt = Instant.parse("2026-07-22T10:00:00Z");
        Instant endedAt = Instant.parse("2026-07-22T10:00:03Z");

        meeting.beginEnding(startedAt);
        meeting.end(endedAt);

        assertThat(meeting.getEndStartedAt()).isEqualTo(startedAt);
        assertThat(meeting.getEndedAt()).isEqualTo(endedAt);
    }

    @Test
    @DisplayName("종료 시작 시각은 null일 수 없다")
    void 종료_시작_시각은_null일_수_없다() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());

        assertThatThrownBy(() -> meeting.beginEnding(null))
                .isInstanceOf(NullPointerException.class);
        assertThat(meeting.isJoinClosed()).isFalse();
    }

    @Test
    @DisplayName("종료 완료 시각은 null일 수 없다")
    void 종료_완료_시각은_null일_수_없다() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now());
        meeting.beginEnding(Instant.now());

        assertThatThrownBy(() -> meeting.end(null))
                .isInstanceOf(NullPointerException.class);
        assertThat(meeting.isEnding()).isTrue();
    }
}
