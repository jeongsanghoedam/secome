package com.ssafy.secome.minutes.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLRestriction;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(
        name = "meeting_minutes",
        uniqueConstraints = @UniqueConstraint(name = "uk_meeting_minutes_meeting_id", columnNames = "meeting_id")
)
// 삭제는 행을 지우지 않고 deleted_at 을 찍는다. 이 애노테이션이 모든 조회에 필터를 자동으로
// 붙인다(문서·폴더와 같은 방식). 유니크 제약은 지운 행도 계속 차지한다 — 그래서 지운 회의의
// 재생성이 DB 차원에서 막히고, 되돌리는 길은 복구(deleted_at = NULL)뿐이다.
@SQLRestriction("deleted_at IS NULL")
public class MeetingMinutes {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Column(nullable = false, length = 300)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    // null 이면 살아 있는 회의록이다. 값이 있으면 휴지통에 있다.
    @Column(name = "deleted_at")
    private Instant deletedAt;

    @Version
    private Long version;

    private MeetingMinutes(
            Long meetingId,
            String title,
            String content,
            Long authorId) {
        this.meetingId = meetingId;
        this.title = title;
        this.content = content;
        this.authorId = authorId;
    }

    public static MeetingMinutes create(
            Long meetingId,
            String title,
            String content,
            Long authorId) {
        return new MeetingMinutes(meetingId, title, content, authorId);
    }

    @PrePersist
    void onPersist() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void update(String title, String content) {
        this.title = title;
        this.content = content;
        this.updatedAt = Instant.now();
    }

    /**
     * setter 아님 — 휴지통으로 보낸다. 문서·폴더의 delete 와 달리 최초 시각 유지 가드가 없다:
     * 회의록은 연쇄 삭제가 없고, 이미 지워진 행은 조회가 걸러 재삭제가 여기까지 오지 않는다.
     */
    public void delete(Instant deletedAt) {
        this.deletedAt = deletedAt;
    }
}
