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
import org.hibernate.annotations.SQLRestriction;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Table(name = "documents")
// 삭제는 행을 지우지 않고 deleted_at 을 찍는다. 이 애노테이션이 모든 조회에 필터를 자동으로 붙여,
// findById 같은 Spring Data 기본 메서드까지 삭제된 행을 걸러 준다(docs/superpowers/specs 참고).
@SQLRestriction("deleted_at IS NULL")
public class Document {

    /**
     * documents.title 컬럼 길이와 같은 값. 요청 검증(@Size)이 이 값을 그대로 써야 한다 —
     * DTO 에 제한이 없으면 초과 입력이 DB 제약 위반으로 500 이 되어 나간다.
     */
    public static final int TITLE_MAX_LENGTH = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id")
    private UUID id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    @Enumerated(EnumType.STRING)
    @Column(name = "category", nullable = false)
    private DocumentCategory category;

    @Column(name = "title", nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(name = "content", columnDefinition = "TEXT")
    private String content;

    @Column(name = "author_id", nullable = false)
    private Long authorId;

    // 문서가 속한 폴더. null 이면 폴더에 속하지 않은 최상위 문서다(docs/adr/0012).
    @Column(name = "folder_id")
    private UUID folderId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // 생성 시에도 채워지므로 NOT NULL. 기존 행은 V2 마이그레이션에서 created_at 으로 채웠다.
    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    // null 이면 살아 있는 문서다. 값이 있으면 휴지통에 있다.
    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @Builder
    public Document(
            Long projectId,
            DocumentCategory category,
            String title,
            String content,
            Long authorId,
            UUID folderId
    ) {
        this.projectId = projectId;
        this.category = category;
        this.title = title;
        this.content = content;
        this.authorId = authorId;
        this.folderId = folderId;
    }

    public void update(DocumentCategory category, String title, String content) {
        this.category = category;
        this.title = title;
        this.content = content;
    }

    public boolean isAuthor(Long memberId) {
        return this.authorId.equals(memberId);
    }

    /**
     * setter 아님 — 소속 폴더만 옮긴다. null 이면 폴더 밖 최상위 문서가 된다.
     *
     * <p>폴더 이동과 달리 사이클 검사가 없다. 문서는 자식을 갖지 않아(docs/adr/0012) 어느 폴더 아래로
     * 옮겨도 고리가 생기지 않는다. 대상 폴더가 같은 프로젝트인지는
     * {@code DocumentService.validateFolderInSameProject} 가 부르기 전에 확인한다.
     */
    public void moveTo(UUID folderId) {
        this.folderId = folderId;
    }

    /**
     * setter 아님 — 제목만 바꾼다. 본문·카테고리·위치는 그대로다.
     *
     * <p>{@code update} 와 나눠 둔 이유: 사이드바에서 제목만 고칠 때 본문을 왕복시키지 않기 위함이다.
     * 편집 화면처럼 셋을 함께 저장할 때는 {@code update} 를 쓴다.
     */
    public void rename(String title) {
        this.title = title;
    }

    /**
     * setter 아님 — 휴지통으로 보낸다. 행은 남고 deleted_at 만 찍힌다.
     * 이미 지워진 문서는 시각을 덮어쓰지 않는다 — 나중에 "이 묶음만 복구" 하려면 최초 시각이 남아야 한다.
     */
    public void delete(LocalDateTime deletedAt) {
        if (this.deletedAt == null) {
            this.deletedAt = deletedAt;
        }
    }
}
