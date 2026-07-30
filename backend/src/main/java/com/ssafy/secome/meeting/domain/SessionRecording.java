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
import java.time.Instant;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 한 세션 동안 회의방의 소리를 하나로 섞어 녹음한 것. 세션 하나에 하나뿐이다.
 *
 * <p>발화자를 구분하지 않기로 했으므로 참가자별로 나누지 않는다. 대화로그는 "누가"가 아니라
 * "언제 무슨 얘기를 했는지"만 보여준다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "session_recording",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_session_recording_session_id", columnNames = "session_id"),
                @UniqueConstraint(name = "uk_session_recording_egress_id", columnNames = "egress_id")
        }
)
public class SessionRecording {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false)
    private Long sessionId;

    /** LiveKit 이 부여한 녹음 작업 식별자. 웹훅이 이 값으로 녹음을 찾는다. */
    @Column(name = "egress_id", nullable = false)
    private String egressId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RecordingStatus status = RecordingStatus.RECORDING;

    /** 저장소에 올라간 오디오 파일의 위치. 완료 전에는 없다. */
    @Column(name = "object_key")
    private String objectKey;

    /**
     * LiveKit 이 실제로 녹음을 시작한 시각. STT 가 돌려주는 "오디오 시작 후 N 초"를 실제 시각으로
     * 바꾸는 기준점이다. 우리가 요청한 시각과는 다르다 — 그 차이만큼 발화 시각이 통째로 밀린다.
     */
    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "ended_at")
    private Instant endedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private SessionRecording(Long sessionId, String egressId) {
        this.sessionId = sessionId;
        this.egressId = egressId;
    }

    public static SessionRecording start(Long sessionId, String egressId) {
        if (sessionId == null) {
            throw new IllegalArgumentException("세션 ID는 필수입니다.");
        }
        if (egressId == null || egressId.isBlank()) {
            throw new IllegalArgumentException("녹음 작업 식별자는 비어 있을 수 없습니다.");
        }
        return new SessionRecording(sessionId, egressId);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }

    public void requestStop() {
        if (status != RecordingStatus.RECORDING) {
            throw new IllegalStateException("녹음 중인 상태에서만 정지를 요청할 수 있습니다: " + status);
        }
        this.status = RecordingStatus.STOPPING;
    }

    /**
     * 파일이 저장소에 올라왔다. 시각은 우리가 요청한 시각이 아니라 LiveKit 이 알려준 실제 녹음
     * 구간을 쓴다.
     *
     * <p>참가자가 모두 나가면 정지를 요청하기 전에도 LiveKit 이 녹음을 끝내므로 RECORDING
     * 에서도 허용한다.
     */
    public void complete(String objectKey, Instant startedAt, Instant endedAt) {
        requireNotFinished();
        if (objectKey == null || objectKey.isBlank()) {
            throw new IllegalArgumentException("녹음 파일 위치는 비어 있을 수 없습니다.");
        }
        Objects.requireNonNull(startedAt, "녹음 시작 시각은 필수입니다.");
        Objects.requireNonNull(endedAt, "녹음 종료 시각은 필수입니다.");
        if (endedAt.isBefore(startedAt)) {
            throw new IllegalArgumentException("녹음 종료 시각은 시작 시각보다 앞설 수 없습니다.");
        }
        this.status = RecordingStatus.COMPLETED;
        this.objectKey = objectKey;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
    }

    public void fail() {
        requireNotFinished();
        this.status = RecordingStatus.FAILED;
    }

    public boolean isRecording() {
        return status == RecordingStatus.RECORDING;
    }

    /**
     * 결과가 확정된 녹음. 완료 소식은 우리가 요청해서 받는 것이 아니라 밖에서 밀려 들어오므로,
     * 같은 소식이 두 번 왔는지 가리는 데 쓴다.
     */
    public boolean isFinished() {
        return status == RecordingStatus.COMPLETED || status == RecordingStatus.FAILED;
    }

    /** 변환할 파일이 준비됐는지. */
    public boolean isTranscribable() {
        return status == RecordingStatus.COMPLETED;
    }

    /**
     * STT 가 준 "오디오 시작 후 몇 초"를 실제 시각으로 바꾼다. 발화를 저장할 때 절대 시각으로
     * 넣어두면, 대화로그 조회는 시각 정렬만으로 끝난다.
     */
    public Instant timeAt(double offsetSeconds) {
        if (startedAt == null) {
            throw new IllegalStateException("녹음이 완료되기 전에는 기준 시각이 없습니다: " + status);
        }
        if (offsetSeconds < 0) {
            throw new IllegalArgumentException("오디오 오프셋은 음수일 수 없습니다: " + offsetSeconds);
        }
        return startedAt.plusMillis(Math.round(offsetSeconds * 1000));
    }

    // 끝난 녹음은 되돌아가지 않는다. 웹훅이 중복으로 와도 결과가 바뀌면 안 된다.
    private void requireNotFinished() {
        if (isFinished()) {
            throw new IllegalStateException("이미 끝난 녹음입니다: " + status);
        }
    }
}
