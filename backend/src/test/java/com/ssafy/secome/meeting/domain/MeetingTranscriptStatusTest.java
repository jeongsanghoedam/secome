package com.ssafy.secome.meeting.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MeetingTranscriptStatusTest {

    private static final SessionTranscriptProgress 녹음중 =
            new SessionTranscriptProgress(RecordingStatus.RECORDING, null);
    private static final SessionTranscriptProgress 파일대기 =
            new SessionTranscriptProgress(RecordingStatus.STOPPING, null);
    private static final SessionTranscriptProgress 변환대기 =
            new SessionTranscriptProgress(RecordingStatus.COMPLETED, TranscriptionStatus.PENDING);
    private static final SessionTranscriptProgress 변환중 =
            new SessionTranscriptProgress(RecordingStatus.COMPLETED, TranscriptionStatus.RUNNING);
    private static final SessionTranscriptProgress 변환완료 =
            new SessionTranscriptProgress(RecordingStatus.COMPLETED, TranscriptionStatus.COMPLETED);
    private static final SessionTranscriptProgress 변환실패 =
            new SessionTranscriptProgress(RecordingStatus.COMPLETED, TranscriptionStatus.FAILED);
    private static final SessionTranscriptProgress 녹음실패 =
            new SessionTranscriptProgress(RecordingStatus.FAILED, null);

    @Test
    @DisplayName("세션이 없으면 아직 아무것도 없다")
    void 세션이_없으면_PENDING() {
        assertThat(MeetingTranscriptStatus.of(List.of())).isEqualTo(MeetingTranscriptStatus.PENDING);
    }

    @Test
    @DisplayName("회의 중이거나 파일을 기다리는 중이면 아직 아무것도 없다")
    void 손댄_흔적이_없으면_PENDING() {
        assertThat(MeetingTranscriptStatus.of(List.of(녹음중, 파일대기, 변환대기)))
                .isEqualTo(MeetingTranscriptStatus.PENDING);
    }

    @Test
    @DisplayName("변환이 돌고 있으면 처리 중이다")
    void 변환중이면_PROCESSING() {
        assertThat(MeetingTranscriptStatus.of(List.of(변환중, 변환대기)))
                .isEqualTo(MeetingTranscriptStatus.PROCESSING);
    }

    @Test
    @DisplayName("끝난 세션과 안 끝난 세션이 섞이면 결과를 확정하지 않는다")
    void 안_끝난_세션이_남으면_PROCESSING() {
        assertThat(MeetingTranscriptStatus.of(List.of(변환완료, 변환대기)))
                .isEqualTo(MeetingTranscriptStatus.PROCESSING);
        assertThat(MeetingTranscriptStatus.of(List.of(변환실패, 변환대기)))
                .isEqualTo(MeetingTranscriptStatus.PROCESSING);
    }

    @Test
    @DisplayName("모든 세션의 발화가 있으면 조회할 수 있다")
    void 전부_완료면_READY() {
        assertThat(MeetingTranscriptStatus.of(List.of(변환완료, 변환완료)))
                .isEqualTo(MeetingTranscriptStatus.READY);
    }

    @Test
    @DisplayName("일부만 잃었으면 남은 것은 조회할 수 있다고 알린다")
    void 일부_실패면_PARTIAL() {
        assertThat(MeetingTranscriptStatus.of(List.of(변환완료, 변환실패)))
                .isEqualTo(MeetingTranscriptStatus.PARTIAL);
        assertThat(MeetingTranscriptStatus.of(List.of(변환완료, 녹음실패)))
                .isEqualTo(MeetingTranscriptStatus.PARTIAL);
    }

    @Test
    @DisplayName("전부 잃었으면 실패다")
    void 전부_실패면_FAILED() {
        assertThat(MeetingTranscriptStatus.of(List.of(녹음실패, 변환실패)))
                .isEqualTo(MeetingTranscriptStatus.FAILED);
    }
}
