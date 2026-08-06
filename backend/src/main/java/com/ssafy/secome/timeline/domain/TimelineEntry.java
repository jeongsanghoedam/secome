package com.ssafy.secome.timeline.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDate;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 연혁의 한 칸. 한 프로젝트의 한 구간에 종류마다 하나다.
 *
 * <p>{@code body} 는 AI 응답 JSON 원본이다. 결정·문서변경·미결·해결·제안·채점을 테이블로 쪼개지
 * 않은 이유는 소비처가 둘뿐이어서다 — 화면이 통째로 그리고, 다음 구간 생성이 통째로 AI 에
 * 되돌려 보낸다. 개별 항목을 조건으로 찾는 요구가 아직 없다.
 *
 * <p>{@code headline} 과 숫자들은 그 JSON 에서 뽑아 따로 둔다. 접힌 카드와 푸시 알림이 본문을
 * 파싱하지 않고 이것만 읽기 때문이다.
 *
 * <p>{@code links} 는 {@code body} 와 형제인 근거 링크 JSON 이다. 백엔드가 아는 ID 를
 * {@code body} 안에 넣지 않는 이유는 그 왕복이 무손실이어야 해서다.
 */
@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "project_timeline_entries",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_project_timeline_entry",
                columnNames = {"project_id", "period_start", "kind"})
)
public class TimelineEntry {

    // project_timeline_entries.headline 컬럼 길이. 밖으로 열지 않는다 — 다른 도메인이 이 상수를
    // 쓰려고 timeline.domain 을 import 하면 규칙 2(도메인끼리는 application 으로만 대화)가 무너진다.
    // 자르는 책임은 응답을 받는 경계(AiServerClient)와 AI 서버가 각자 진다.
    private static final int HEADLINE_MAX_LENGTH = 100;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    /** 그 주 월요일. 한국 시각 기준으로 가른다 — {@link TimelinePeriod} 참고. */
    @Column(name = "period_start", nullable = false)
    private LocalDate periodStart;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, length = 16)
    private EntryKind kind;

    @Column(name = "headline", nullable = false, length = HEADLINE_MAX_LENGTH)
    private String headline;

    @Column(name = "body", columnDefinition = "TEXT", nullable = false)
    private String body;

    /** 제안(FORECAST)에는 없다 — 근거로 걸 회의록도 바뀐 문서도 아직 없다. */
    @Column(name = "links", columnDefinition = "TEXT")
    private String links;

    @Column(name = "meeting_count", nullable = false)
    private int meetingCount;

    @Column(name = "decision_count", nullable = false)
    private int decisionCount;

    @Column(name = "applied_revision_count", nullable = false)
    private int appliedRevisionCount;

    @Column(name = "open_issue_count", nullable = false)
    private int openIssueCount;

    @Column(name = "resolved_count", nullable = false)
    private int resolvedCount;

    @Column(name = "generated_at", nullable = false)
    private Instant generatedAt;

    private TimelineEntry(Long projectId, TimelinePeriod period, EntryKind kind,
            TimelineContent content, TimelineCounts counts, Instant generatedAt) {
        this.projectId = projectId;
        this.periodStart = period.start();
        this.kind = kind;
        this.generatedAt = generatedAt;
        applyContent(content, counts);
    }

    public static TimelineEntry create(Long projectId, TimelinePeriod period, EntryKind kind,
            TimelineContent content, TimelineCounts counts, Instant generatedAt) {
        return new TimelineEntry(projectId, period, kind, content, counts, generatedAt);
    }

    /**
     * setter 아님 — 같은 구간을 다시 만들었을 때 내용만 갈아끼운다. 프로젝트·구간·종류는 이 항목의
     * 정체라서 바뀌지 않는다.
     *
     * <p><b>부를 수 있는지는 부르는 쪽이 판단한다.</b> 도래한 구간의 제안은 채점의 기준선이라
     * 얼려야 하는데, 그 판단에는 "지금"이 필요해서 엔티티가 혼자 결정할 수 없다.
     */
    public void regenerate(TimelineContent content, TimelineCounts counts, Instant generatedAt) {
        applyContent(content, counts);
        this.generatedAt = generatedAt;
    }

    /** 이 항목이 얼어붙었는가 — 도래한 구간의 제안은 다시 만들지 않는다. */
    public boolean isFrozenAt(Instant now) {
        return kind == EntryKind.FORECAST && period().hasArrivedBy(now);
    }

    public TimelinePeriod period() {
        return new TimelinePeriod(periodStart);
    }

    private void applyContent(TimelineContent content, TimelineCounts counts) {
        this.headline = content.headline();
        this.body = content.body();
        this.links = content.links();
        this.meetingCount = counts.meetings();
        this.decisionCount = counts.decisions();
        this.appliedRevisionCount = counts.appliedRevisions();
        this.openIssueCount = counts.openIssues();
        this.resolvedCount = counts.resolved();
    }
}
