package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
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
        assertThatThrownBy(() -> Meeting.create(1L, title, Instant.now(), Instant.now()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("생성 직후에는 진행 중도 종료도 아니다")
    void 생성_직후_상태() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());

        assertThat(meeting.isEnding()).isFalse();
        assertThat(meeting.isEnded()).isFalse();
        assertThat(meeting.isJoinClosed()).isFalse();
    }

    @Test
    @DisplayName("beginEnding 이후에는 진행 중이고, 입장은 막히지만 아직 종료는 아니다")
    void beginEnding_이후_상태() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());

        meeting.beginEnding(Instant.now());

        assertThat(meeting.isEnding()).isTrue();
        assertThat(meeting.isEnded()).isFalse();
        assertThat(meeting.isJoinClosed()).isTrue();
    }

    @Test
    @DisplayName("beginEnding 이후 end까지 호출하면 완전히 종료된다")
    void end_이후_상태() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        meeting.beginEnding(Instant.now());

        meeting.end(Instant.now());

        assertThat(meeting.isEnding()).isFalse();
        assertThat(meeting.isEnded()).isTrue();
        assertThat(meeting.isJoinClosed()).isTrue();
    }

    @Test
    @DisplayName("이미 beginEnding된 회의에 다시 beginEnding을 호출하면 예외")
    void 중복_beginEnding() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        meeting.beginEnding(Instant.now());

        assertThatThrownBy(() -> meeting.beginEnding(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("이미 종료된 회의에 다시 beginEnding을 호출하면 예외")
    void 종료된_회의에_beginEnding() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        meeting.beginEnding(Instant.now());
        meeting.end(Instant.now());

        assertThatThrownBy(() -> meeting.beginEnding(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("beginEnding 없이 end를 호출하면 예외")
    void beginEnding_없이_end() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());

        assertThatThrownBy(() -> meeting.end(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("종료 시작 시각과 종료 완료 시각을 각각 기록한다")
    void 종료_시각_기록() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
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
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());

        assertThatThrownBy(() -> meeting.beginEnding(null))
                .isInstanceOf(NullPointerException.class);
        assertThat(meeting.isJoinClosed()).isFalse();
    }

    @Test
    @DisplayName("종료 완료 시각은 null일 수 없다")
    void 종료_완료_시각은_null일_수_없다() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        meeting.beginEnding(Instant.now());

        assertThatThrownBy(() -> meeting.end(null))
                .isInstanceOf(NullPointerException.class);
        assertThat(meeting.isEnding()).isTrue();
    }

    @Test
    @DisplayName("여유를 명백히 넘겨 과거인 시작 시각이면 예외")
    void 과거_시작시각() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Instant past = now.minus(Duration.ofDays(1));

        assertThatThrownBy(() -> Meeting.create(1L, "제목", past, now))
                .isInstanceOf(MeetingStartTimeInPastException.class);
    }

    @Test
    @DisplayName("현재 시각으로 시작하는 회의는 허용한다")
    void 현재_시작시각_허용() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");

        Meeting meeting = Meeting.create(1L, "제목", now, now);

        assertThat(meeting.getStartAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("취소하면 입장이 막히고 취소 상태가 된다")
    void 취소() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        Instant canceledAt = Instant.parse("2026-07-22T09:00:00Z");

        meeting.cancel(canceledAt);

        assertThat(meeting.isCanceled()).isTrue();
        assertThat(meeting.isJoinClosed()).isTrue();
        assertThat(meeting.getCanceledAt()).isEqualTo(canceledAt);
    }

    @Test
    @DisplayName("이미 취소된 회의를 다시 취소하면 예외")
    void 중복_취소() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        meeting.cancel(Instant.now());

        assertThatThrownBy(() -> meeting.cancel(Instant.now()))
                .isInstanceOf(MeetingNotModifiableException.class);
    }

    @Test
    @DisplayName("종료 절차가 시작된 회의는 취소할 수 없다")
    void 종료중_취소_불가() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        meeting.beginEnding(Instant.now());

        assertThatThrownBy(() -> meeting.cancel(Instant.now()))
                .isInstanceOf(MeetingNotModifiableException.class);
    }

    @Test
    @DisplayName("예약 상태에서 제목을 바꾼다")
    void 제목_변경() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());

        meeting.changeTitle("새 제목");

        assertThat(meeting.getTitle()).isEqualTo("새 제목");
    }

    @Test
    @DisplayName("빈 제목으로는 바꿀 수 없다")
    void 빈_제목_변경() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());

        assertThatThrownBy(() -> meeting.changeTitle(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("예약 상태에서 시작 시각을 미룬다")
    void 시각_변경() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Meeting meeting = Meeting.create(1L, "제목", now, now);
        Instant later = now.plusSeconds(3600);

        meeting.reschedule(later, now);

        assertThat(meeting.getStartAt()).isEqualTo(later);
    }

    @Test
    @DisplayName("과거로는 시각을 바꿀 수 없다")
    void 과거로_시각_변경() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Meeting meeting = Meeting.create(1L, "제목", now, now);

        assertThatThrownBy(() -> meeting.reschedule(now.minus(Duration.ofDays(1)), now))
                .isInstanceOf(MeetingStartTimeInPastException.class);
    }

    @Test
    @DisplayName("취소된 회의는 수정할 수 없다")
    void 취소된_회의_수정_불가() {
        Meeting meeting = Meeting.create(1L, "제목", Instant.now(), Instant.now());
        meeting.cancel(Instant.now());

        assertThatThrownBy(() -> meeting.changeTitle("새 제목"))
                .isInstanceOf(MeetingNotModifiableException.class);
    }

    private static final Duration LEAD = Duration.ofMinutes(5);

    @Test
    @DisplayName("입장 창이 열리기 전(시작 리드타임 이전)이면 아직 입장할 수 없다")
    void 입장_창_이전() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Meeting meeting = Meeting.create(1L, "제목", now.plus(Duration.ofMinutes(10)), now);

        assertThat(meeting.isNotYetJoinable(now, LEAD)).isTrue();
        assertThat(meeting.isNoLongerJoinable(now, Duration.ZERO)).isFalse();
    }

    @Test
    @DisplayName("창이 열려 있고 세션 소요시간 안이면 입장할 수 있다")
    void 입장_가능() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Meeting meeting = Meeting.create(1L, "제목", now, now);

        assertThat(meeting.isNotYetJoinable(now, LEAD)).isFalse();
        assertThat(meeting.isNoLongerJoinable(now, Duration.ofMinutes(20))).isFalse();
    }

    @Test
    @DisplayName("세션 계획 소요시간이 지나면 더는 입장할 수 없다")
    void 소요시간_경과() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Meeting meeting = Meeting.create(1L, "제목", now, now);

        assertThat(meeting.isNoLongerJoinable(now.plus(Duration.ofMinutes(21)), Duration.ofMinutes(20)))
                .isTrue();
    }

    @Test
    @DisplayName("세션 계획이 없으면 시작 시각이 한참 지나도 입장을 막지 않는다")
    void 세션없음_자동종료_안함() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Meeting meeting = Meeting.create(1L, "제목", now, now);

        assertThat(meeting.isNoLongerJoinable(now.plus(Duration.ofHours(10)), Duration.ZERO)).isFalse();
    }

    @Test
    @DisplayName("취소된 회의는 더는 입장할 수 없다")
    void 취소_입장불가() {
        Instant now = Instant.parse("2026-07-22T10:00:00Z");
        Meeting meeting = Meeting.create(1L, "제목", now, now);
        meeting.cancel(now);

        assertThat(meeting.isNoLongerJoinable(now, Duration.ofMinutes(20))).isTrue();
    }
}
