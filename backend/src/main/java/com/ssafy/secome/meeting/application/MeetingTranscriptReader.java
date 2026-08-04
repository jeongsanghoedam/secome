package com.ssafy.secome.meeting.application;

import com.ssafy.secome.ai.application.TranscribedUtterance;
import com.ssafy.secome.meeting.domain.SessionUtterance;
import com.ssafy.secome.meeting.domain.SessionUtteranceRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

// 다른 도메인(minutes)이 회의 전체 STT를 읽는 경계. 저장된 절대 시각을 AI 서버가 받는
// 형태(오프셋 초)로 되돌리는 것까지가 여기 일이다 — 그 환산 기준을 아는 건 meeting뿐이다.
@Component
@RequiredArgsConstructor
public class MeetingTranscriptReader {

    private final SessionUtteranceRepository sessionUtteranceRepository;

    // 변환이 끝난 세션의 발화를 모아 말한 순서대로 돌려준다. 하나도 없으면 빈 목록.
    public List<TranscribedUtterance> readByMeetingId(Long meetingId) {
        List<SessionUtterance> utterances = sessionUtteranceRepository.findByMeetingIdOrderBySpokenAt(meetingId);
        if (utterances.isEmpty()) {
            return List.of();
        }
        // 세션마다 녹음이 따로라 세션별 오프셋을 그대로 주면 0초가 여러 번 나와 타임라인이
        // 겹친다. 회의의 첫 발화를 0초로 삼아 회의 하나가 한 줄로 이어지게 한다.
        Instant base = utterances.getFirst().getSpokenAt();
        return utterances.stream()
                .map(utterance -> new TranscribedUtterance(
                        secondsFrom(base, utterance.getSpokenAt()),
                        secondsFrom(base, utterance.getEndedAt()),
                        utterance.getText()))
                .toList();
    }

    // 소수 2자리. AI는 이 값을 mm:ss로 찍기만 해서 그 아래는 의미가 없다.
    private static double secondsFrom(Instant base, Instant at) {
        return Math.round(Duration.between(base, at).toMillis() / 10.0) / 100.0;
    }
}
