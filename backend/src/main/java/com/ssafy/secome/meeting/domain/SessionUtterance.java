package com.ssafy.secome.meeting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 한 번의 발화. 누가 말했는지는 담지 않는다 — 방 전체 소리를 하나로 섞어 녹음하므로 알 수 없다.
 *
 * <p>STT 는 "오디오 시작 후 몇 초"를 주지만 여기에는 <b>절대 시각</b>으로 저장한다. 그래야
 * 대화로그 조회가 시각 정렬만으로 끝나고, 녹음마다 기준점을 다시 들고 다니지 않아도 된다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "session_utterance")
public class SessionUtterance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transcription_id", nullable = false)
    private Long transcriptionId;

    @Column(name = "spoken_at", nullable = false)
    private Instant spokenAt;

    @Column(name = "ended_at", nullable = false)
    private Instant endedAt;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String text;

    private SessionUtterance(Long transcriptionId, Instant spokenAt, Instant endedAt, String text) {
        this.transcriptionId = transcriptionId;
        this.spokenAt = spokenAt;
        this.endedAt = endedAt;
        this.text = text;
    }

    public static SessionUtterance of(Long transcriptionId, Instant spokenAt, Instant endedAt, String text) {
        Objects.requireNonNull(transcriptionId, "대화기록 ID는 필수입니다.");
        Objects.requireNonNull(spokenAt, "발화 시작 시각은 필수입니다.");
        Objects.requireNonNull(endedAt, "발화 종료 시각은 필수입니다.");
        if (endedAt.isBefore(spokenAt)) {
            throw new IllegalArgumentException("발화 종료 시각은 시작 시각보다 앞설 수 없습니다.");
        }
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("발화 내용은 비어 있을 수 없습니다.");
        }
        return new SessionUtterance(transcriptionId, spokenAt, endedAt, text);
    }
}
