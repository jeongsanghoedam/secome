package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SessionRecordingTest {

    private static final Instant RECORDED_FROM = Instant.parse("2026-07-29T01:00:00Z");
    private static final Instant RECORDED_TO = Instant.parse("2026-07-29T01:20:00Z");

    private SessionRecording recording() {
        return SessionRecording.start(1L, "EG_abc");
    }

    private SessionRecording completed() {
        SessionRecording recording = recording();
        recording.complete("meeting/1/session/1.ogg", RECORDED_FROM, RECORDED_TO);
        return recording;
    }

    @Test
    @DisplayName("갓 시작한 녹음은 아직 변환할 수 없다")
    void 시작_직후_변환_불가() {
        assertThat(recording().isTranscribable()).isFalse();
    }

    @Test
    @DisplayName("파일이 올라오면 변환할 수 있다")
    void 완료되면_변환_가능() {
        SessionRecording recording = recording();
        recording.requestStop();

        recording.complete("meeting/1/session/1.ogg", RECORDED_FROM, RECORDED_TO);

        assertThat(recording.isTranscribable()).isTrue();
        assertThat(recording.getObjectKey()).isEqualTo("meeting/1/session/1.ogg");
    }

    @Test
    @DisplayName("발화 시각의 기준점은 LiveKit 이 알려준 실제 녹음 구간이다")
    void 실제_녹음_구간을_기준점으로_삼는다() {
        SessionRecording recording = completed();

        assertThat(recording.getStartedAt()).isEqualTo(RECORDED_FROM);
        assertThat(recording.getEndedAt()).isEqualTo(RECORDED_TO);
    }

    @Test
    @DisplayName("오디오 오프셋을 실제 시각으로 바꾼다")
    void 오프셋을_실제_시각으로() {
        SessionRecording recording = completed();

        assertThat(recording.timeAt(0)).isEqualTo(RECORDED_FROM);
        assertThat(recording.timeAt(192.5)).isEqualTo(RECORDED_FROM.plusMillis(192_500));
    }

    @Test
    @DisplayName("녹음이 완료되기 전에는 기준 시각이 없어 오프셋을 환산할 수 없다")
    void 완료_전_환산_불가() {
        assertThatThrownBy(() -> recording().timeAt(10))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("음수 오프셋은 거부한다")
    void 음수_오프셋() {
        SessionRecording recording = completed();

        assertThatThrownBy(() -> recording.timeAt(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("정지를 요청하기 전에 끝나도 완료할 수 있다 — 참가자가 모두 먼저 나간 경우")
    void 정지_요청_없이_완료() {
        assertThat(completed().isTranscribable()).isTrue();
    }

    @Test
    @DisplayName("웹훅이 중복으로 와도 이미 끝난 녹음은 다시 완료되지 않는다")
    void 완료_중복_거부() {
        SessionRecording recording = completed();

        assertThatThrownBy(() -> recording.complete("other", RECORDED_FROM, RECORDED_TO))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("실패한 녹음은 변환 대상이 아니다")
    void 실패하면_변환_대상_아님() {
        SessionRecording recording = recording();

        recording.fail();

        assertThat(recording.isTranscribable()).isFalse();
    }

    @Test
    @DisplayName("실패한 녹음을 완료로 되돌릴 수 없다")
    void 실패_후_완료_거부() {
        SessionRecording recording = recording();
        recording.fail();

        assertThatThrownBy(() -> recording.complete("key", RECORDED_FROM, RECORDED_TO))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("정지는 녹음 중일 때만 요청할 수 있다")
    void 정지_중복_요청_거부() {
        SessionRecording recording = recording();
        recording.requestStop();

        assertThatThrownBy(recording::requestStop)
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("종료 시각이 시작 시각보다 앞서면 예외")
    void 역전된_녹음_구간() {
        SessionRecording recording = recording();

        assertThatThrownBy(() -> recording.complete("key", RECORDED_TO, RECORDED_FROM))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("녹음 작업 식별자가 비면 예외 — 웹훅이 녹음을 찾을 수 없다")
    void 빈_식별자() {
        assertThatThrownBy(() -> SessionRecording.start(1L, " "))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("세션이 없으면 예외")
    void 세션_없음() {
        assertThatThrownBy(() -> SessionRecording.start(null, "EG_abc"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
