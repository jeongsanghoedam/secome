package com.ssafy.secome.meeting.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 녹음 하나를 텍스트로 바꾸는 작업. 녹음 하나에 하나뿐이다.
 *
 * <p>{@link SessionRecording} 과 나눈 이유는 두 상태가 다른 것을 말하기 때문이다.
 * 녹음이 {@code COMPLETED} 라는 것은 "파일이 준비됐다" 까지고, "변환했는가 / 몇 번 실패했는가"
 * 는 이쪽이 답한다.
 *
 * <p>이 행은 <b>스케줄러가 만든다.</b> 웹훅이 만들면 일감이 이벤트에서 나오는데, 이벤트는 한 번
 * 지나가면 없어서 생성이 빠진 녹음을 아무도 다시 보지 않는다. 상태에서 파생시키면 녹음이 어떤
 * 경로로 완료됐든 결국 집힌다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "session_transcription",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_session_transcription_recording_id", columnNames = "recording_id")
)
public class SessionTranscription {

    /** 실패 사유는 사람이 읽는 단서일 뿐이라 길면 자른다. 컬럼 길이를 넘겨 저장이 깨지면 안 된다. */
    private static final int MAX_ERROR_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recording_id", nullable = false)
    private Long recordingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TranscriptionStatus status = TranscriptionStatus.PENDING;

    /** 선점할 때마다 는다. 크래시로 버려진 선점도 한 번으로 센다 — 그러지 않으면 영원히 재시도한다. */
    @Column(nullable = false)
    private int attempts = 0;

    @Column(name = "last_error", length = MAX_ERROR_LENGTH)
    private String lastError;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * 선점이 버려졌는지 재는 기준이다. 상태가 바뀔 때마다 갱신된다.
     *
     * <p>JPA 콜백에 맡기지 않고 상태를 바꾸는 메서드가 직접 넣는다. 콜백은 flush 시점에야 돌아서,
     * 같은 트랜잭션 안에서 방금 선점한 것을 다시 판단하면 낡은 값을 보게 된다.
     */
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    private SessionTranscription(Long recordingId) {
        this.recordingId = recordingId;
    }

    /** 변환할 파일이 준비된 녹음을 대기열에 올린다. */
    public static SessionTranscription register(Long recordingId) {
        Objects.requireNonNull(recordingId, "녹음 ID는 필수입니다.");
        return new SessionTranscription(recordingId);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
        this.updatedAt = this.createdAt;
    }

    /**
     * 집어갈 수 있는가. 대기 중이거나, 선점해 놓고 너무 오래 소식이 없어 버려진 것으로 볼 때다.
     *
     * <p>버려진 선점을 되찾지 않으면 변환 중에 서버가 죽은 녹음이 {@code RUNNING} 에 영원히
     * 남는다. 아무도 다시 집지 않아 그 세션만 조용히 대화로그가 빈다.
     */
    public boolean isPickable(Instant now, Duration abandonedAfter) {
        return switch (status) {
            case PENDING -> true;
            case RUNNING -> updatedAt.plus(abandonedAfter).isBefore(now);
            case COMPLETED, FAILED -> false;
        };
    }

    /** 선점한다. 이후 STT 호출은 트랜잭션 밖에서 돈다. */
    public void start(Instant now, Duration abandonedAfter) {
        if (!isPickable(now, abandonedAfter)) {
            throw new IllegalStateException("집을 수 없는 대화기록입니다: " + status);
        }
        this.status = TranscriptionStatus.RUNNING;
        this.attempts++;
        this.updatedAt = now;
    }

    public void complete() {
        requireRunning();
        this.status = TranscriptionStatus.COMPLETED;
        this.lastError = null;
        this.updatedAt = Instant.now();
    }

    /**
     * 다시 시도한다. 상한을 넘으면 그 자리에서 확정한다.
     *
     * <p>서버 오류·타임아웃처럼 <b>다음번엔 될 수도 있는</b> 실패에만 쓴다.
     */
    public void retryLater(String reason, int maxAttempts) {
        requireRunning();
        this.lastError = truncate(reason);
        this.status = attempts >= maxAttempts ? TranscriptionStatus.FAILED : TranscriptionStatus.PENDING;
        this.updatedAt = Instant.now();
    }

    /**
     * 재시도 없이 확정한다.
     *
     * <p>파일이 너무 크거나 형식을 알 수 없는 경우처럼 <b>다시 불러도 결과가 같은</b> 실패에
     * 쓴다. 구분하지 않으면 같은 파일을 상한까지 내려받아 올리며 시간과 호출비만 쓴다.
     */
    public void giveUp(String reason) {
        requireRunning();
        this.lastError = truncate(reason);
        this.status = TranscriptionStatus.FAILED;
        this.updatedAt = Instant.now();
    }

    public boolean isCompleted() {
        return status == TranscriptionStatus.COMPLETED;
    }

    private void requireRunning() {
        if (status != TranscriptionStatus.RUNNING) {
            throw new IllegalStateException("선점한 대화기록만 결과를 확정할 수 있습니다: " + status);
        }
    }

    private static String truncate(String reason) {
        if (reason == null) {
            return null;
        }
        return reason.length() <= MAX_ERROR_LENGTH ? reason : reason.substring(0, MAX_ERROR_LENGTH);
    }
}
