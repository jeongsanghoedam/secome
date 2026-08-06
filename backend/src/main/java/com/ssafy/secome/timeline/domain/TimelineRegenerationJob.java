package com.ssafy.secome.timeline.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 사람이 "이 주를 다시 만들라" 고 누른 요청 한 건.
 *
 * <p>생성이 20초~2분 걸려 HTTP 응답 안에 담을 수 없다. 요청은 202 로 끊고 진행 상태를 여기 남겨
 * 화면이 폴링한다.
 *
 * <p><b>결과물은 여기 없다.</b> 만들어진 연혁 항목은 {@link TimelineEntry} 로 가고, 이 행은 성공
 * 여부와 실패 사유만 들고 있다 — 끝난 잡의 값어치는 "왜 안 됐는지" 한 줄뿐이다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "timeline_regeneration_jobs")
public class TimelineRegenerationJob {

    /** {@code failure_reason} 컬럼 길이. 넘치면 저장이 DB 에서 깨지므로 여기서 자른다. */
    private static final int FAILURE_REASON_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 16)
    private RegenerationStatus status;

    @Column(name = "failure_reason", length = FAILURE_REASON_MAX_LENGTH)
    private String failureReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    private TimelineRegenerationJob(Long projectId, TimelinePeriod period, Long requesterId) {
        this.projectId = projectId;
        this.periodStart = period.start();
        this.requesterId = requesterId;
        this.status = RegenerationStatus.PENDING;
    }

    public static TimelineRegenerationJob queue(Long projectId, TimelinePeriod period, Long requesterId) {
        return new TimelineRegenerationJob(projectId, period, requesterId);
    }

    @PrePersist
    void onPersist() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void markProcessing() {
        this.status = RegenerationStatus.PROCESSING;
        this.updatedAt = Instant.now();
    }

    public void complete() {
        this.status = RegenerationStatus.COMPLETED;
        this.updatedAt = Instant.now();
    }

    /** 사유가 없거나 지나치게 길어도 저장은 깨지지 않아야 한다 — 실패를 기록하다 또 실패하면 잡이 영원히 PROCESSING 이다. */
    public void fail(String reason) {
        this.status = RegenerationStatus.FAILED;
        this.failureReason = truncate(reason);
        this.updatedAt = Instant.now();
    }

    public TimelinePeriod period() {
        return new TimelinePeriod(periodStart);
    }

    private static String truncate(String reason) {
        if (reason == null || reason.isBlank()) {
            return "알 수 없는 오류";
        }
        return reason.length() <= FAILURE_REASON_MAX_LENGTH
                ? reason : reason.substring(0, FAILURE_REASON_MAX_LENGTH);
    }
}
