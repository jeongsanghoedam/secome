package com.ssafy.secome.document.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Table(name = "documents")
public class Document {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false)
    private DocumentCategory category;

    @Column(name = "title", nullable = false, length = 300)
    private String title;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    @Column(name = "meeting_id")
    private Long meetingId;

    // 상위 문서. 최상위 문서는 null 이다. 연관관계 대신 ID 만 둔다 — 트리는 한 번에 다 읽어서 메모리에서 엮는다.
    @Column(name = "parent_id")
    private UUID parentId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 생성 시에도 채워지므로 NOT NULL. 기존 행은 V2 마이그레이션에서 created_at 으로 채웠다.
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Builder
    public Document(
            Long projectId,
            DocumentCategory category,
            String title,
            String content,
            Long authorId,
            Long meetingId,
            UUID parentId
    ) {
        this.projectId = projectId;
        this.category = category;
        this.title = title;
        this.content = content;
        this.authorId = authorId;
        this.meetingId = meetingId;
        this.parentId = parentId;
    }

    public void update(DocumentCategory category, String title, String content) {
        this.category = category;
        this.title = title;
        this.content = content;
    }

    public boolean isAuthor(Long memberId) {
        return this.authorId.equals(memberId);
    }
}
