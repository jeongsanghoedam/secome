package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SessionTranscriptionTest {

    private static final Instant NOW = Instant.parse("2026-07-30T12:00:00Z");
    private static final Duration ABANDONED_AFTER = Duration.ofMinutes(15);
    private static final int MAX_ATTEMPTS = 5;

    private SessionTranscription registered() {
        return SessionTranscription.register(1L);
    }

    private SessionTranscription running() {
        SessionTranscription transcription = registered();
        transcription.start(NOW, ABANDONED_AFTER);
        return transcription;
    }

    @Test
    @DisplayName("대기열에 오른 직후에는 집어갈 수 있다")
    void 등록_직후_집을_수_있다() {
        SessionTranscription transcription = registered();

        assertThat(transcription.getStatus()).isEqualTo(TranscriptionStatus.PENDING);
        assertThat(transcription.getAttempts()).isZero();
        assertThat(transcription.isPickable(NOW, ABANDONED_AFTER)).isTrue();
    }

    @Test
    @DisplayName("선점하면 시도 횟수가 늘고 다른 곳이 집어가지 못한다")
    void 선점하면_배타적이다() {
        SessionTranscription transcription = running();

        assertThat(transcription.getStatus()).isEqualTo(TranscriptionStatus.RUNNING);
        assertThat(transcription.getAttempts()).isEqualTo(1);
        assertThat(transcription.isPickable(NOW.plusSeconds(60), ABANDONED_AFTER)).isFalse();
    }

    @Test
    @DisplayName("선점해 놓고 오래 소식이 없으면 버려진 것으로 보고 되찾는다")
    void 버려진_선점을_되찾는다() {
        SessionTranscription transcription = running();

        // 변환 도중 서버가 죽으면 RUNNING 인 채로 남는다. 되찾지 않으면 아무도 다시 집지 않아
        // 그 세션만 조용히 대화로그가 빈다.
        Instant longAfter = NOW.plus(ABANDONED_AFTER).plusSeconds(1);
        assertThat(transcription.isPickable(longAfter, ABANDONED_AFTER)).isTrue();

        transcription.start(longAfter, ABANDONED_AFTER);
        assertThat(transcription.getAttempts()).isEqualTo(2);
    }

    @Test
    @DisplayName("끝난 것은 다시 집지 않는다")
    void 끝난_것은_집지_않는다() {
        SessionTranscription completed = running();
        completed.complete();

        SessionTranscription failed = running();
        failed.giveUp("형식을 알 수 없음");

        Instant longAfter = NOW.plus(Duration.ofDays(1));
        assertThat(completed.isPickable(longAfter, ABANDONED_AFTER)).isFalse();
        assertThat(failed.isPickable(longAfter, ABANDONED_AFTER)).isFalse();
    }

    @Test
    @DisplayName("다시 해도 같은 실패는 재시도하지 않고 그 자리에서 확정한다")
    void 영구_실패는_즉시_확정된다() {
        SessionTranscription transcription = running();

        transcription.giveUp("녹음 파일이 너무 큽니다");

        assertThat(transcription.getStatus()).isEqualTo(TranscriptionStatus.FAILED);
        assertThat(transcription.getAttempts()).isEqualTo(1);
        assertThat(transcription.getLastError()).isEqualTo("녹음 파일이 너무 큽니다");
    }

    @Test
    @DisplayName("일시적 실패는 상한 전까지 대기열로 돌아간다")
    void 일시적_실패는_다시_대기한다() {
        SessionTranscription transcription = running();

        transcription.retryLater("504 Gateway Timeout", MAX_ATTEMPTS);

        assertThat(transcription.getStatus()).isEqualTo(TranscriptionStatus.PENDING);
        assertThat(transcription.isPickable(NOW, ABANDONED_AFTER)).isTrue();
    }

    @Test
    @DisplayName("일시적 실패도 상한을 넘으면 확정된다")
    void 상한을_넘으면_확정된다() {
        SessionTranscription transcription = registered();

        Instant at = NOW;
        for (int i = 0; i < MAX_ATTEMPTS; i++) {
            transcription.start(at, ABANDONED_AFTER);
            transcription.retryLater("503", MAX_ATTEMPTS);
            at = at.plusSeconds(60);
        }

        assertThat(transcription.getAttempts()).isEqualTo(MAX_ATTEMPTS);
        assertThat(transcription.getStatus()).isEqualTo(TranscriptionStatus.FAILED);
    }

    @Test
    @DisplayName("선점하지 않은 것의 결과는 확정할 수 없다")
    void 선점하지_않으면_확정할_수_없다() {
        SessionTranscription transcription = registered();

        assertThatThrownBy(transcription::complete).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> transcription.giveUp("사유")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("집을 수 없는 것을 선점하려 하면 거부한다")
    void 집을_수_없으면_선점하지_못한다() {
        SessionTranscription transcription = running();

        assertThatThrownBy(() -> transcription.start(NOW.plusSeconds(60), ABANDONED_AFTER))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("실패 사유가 길어도 컬럼 길이를 넘기지 않는다")
    void 실패_사유는_잘린다() {
        SessionTranscription transcription = running();

        transcription.giveUp("x".repeat(1000));

        assertThat(transcription.getLastError()).hasSize(500);
    }
}
