package com.ssafy.secome.document.domain;

import com.ssafy.secome.global.common.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "documents")
public class Document extends BaseEntity {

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

    @Builder
    public Document(
            Long projectId,
            DocumentCategory category,
            String title,
            String content,
            Long authorId,
            Long meetingId
    ) {
        this.projectId = projectId;
        this.category = category;
        this.title = title;
        this.content = content;
        this.authorId = authorId;
        this.meetingId = meetingId;
    }

    public void update(DocumentCategory category, String title, String content) {
        this.category = category;
        this.title = title;
        this.content = content;
    }
}
