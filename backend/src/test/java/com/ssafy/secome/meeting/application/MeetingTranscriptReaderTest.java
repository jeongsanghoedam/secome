package com.ssafy.secome.meeting.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;

import com.ssafy.secome.ai.application.TranscribedUtterance;
import com.ssafy.secome.meeting.domain.SessionUtterance;
import com.ssafy.secome.meeting.domain.SessionUtteranceRepository;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class MeetingTranscriptReaderTest {

    private static final Instant BASE = Instant.parse("2026-07-31T01:00:00Z");

    @Mock
    private SessionUtteranceRepository sessionUtteranceRepository;

    @InjectMocks
    private MeetingTranscriptReader meetingTranscriptReader;

    @Test
    @DisplayName("첫 발화를 0초로 삼아 상대 초로 환산한다")
    void 첫_발화가_0초() {
        given(sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(1L)).willReturn(List.of(
                SessionUtterance.of(100L, BASE, BASE.plusMillis(4240), "오늘은 로그인 방식을 정하겠습니다."),
                SessionUtterance.of(100L, BASE.plusMillis(4240), BASE.plusMillis(9100), "구글 로그인이 좋겠습니다.")));

        List<TranscribedUtterance> result = meetingTranscriptReader.readByMeetingId(1L);

        assertThat(result).containsExactly(
                new TranscribedUtterance(0.0, 4.24, "오늘은 로그인 방식을 정하겠습니다."),
                new TranscribedUtterance(4.24, 9.1, "구글 로그인이 좋겠습니다."));
    }

    @Test
    @DisplayName("세션이 여러 개여도 회의 첫 발화 기준으로 이어진다 — 세션마다 0초로 돌아가지 않는다")
    void 세션이_여러개여도_한_타임라인() {
        Instant secondSession = BASE.plusSeconds(900);
        given(sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(1L)).willReturn(List.of(
                SessionUtterance.of(100L, BASE, BASE.plusSeconds(4), "첫 세션 발화"),
                SessionUtterance.of(200L, secondSession, secondSession.plusSeconds(3), "두 번째 세션 발화")));

        List<TranscribedUtterance> result = meetingTranscriptReader.readByMeetingId(1L);

        assertThat(result).extracting(TranscribedUtterance::startSeconds).containsExactly(0.0, 900.0);
        assertThat(result).extracting(TranscribedUtterance::endSeconds).containsExactly(4.0, 903.0);
    }

    @Test
    @DisplayName("발화가 없으면 빈 목록 — 기준 시각을 찾지 않는다")
    void 발화_없음() {
        given(sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(1L)).willReturn(List.of());

        assertThat(meetingTranscriptReader.readByMeetingId(1L)).isEmpty();
    }
}
