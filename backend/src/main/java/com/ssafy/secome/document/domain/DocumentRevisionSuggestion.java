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
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.LastModifiedDate;
import org.springframework.data.jpa.domain.support.AuditingEntityListener;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EntityListeners(AuditingEntityListener.class)
@Table(name = "document_revision_suggestions")
public class DocumentRevisionSuggestion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // 한 번의 잡 생성 호출에서 만든 제안들을 묶는 키. 폴링이 "최신 잡"을 가리는 데 쓴다
    @Column(name = "job_id", nullable = false)
    private UUID jobId;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    // 근거 회의. 폴링이 이 키로 조회한다
    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    // 고칠 문서. ID 참조만 — 연관관계 매핑 금지 컨벤션
    @Column(name = "document_id", nullable = false)
    private UUID documentId;

    // 요청 시점 문서 제목 스냅샷 — 문서가 그 사이 삭제돼도 폴링 응답에 제목을 보여줄 수 있다
    @Column(name = "document_title", nullable = false)
    private String documentTitle;

    // 요청 시점 문서 본문 스냅샷 — diff 기준이자 덮어쓰기 감지 기준
    @Column(name = "original_content", columnDefinition = "TEXT", nullable = false)
    private String originalContent;

    @Column(name = "suggested_content", columnDefinition = "TEXT")
    private String suggestedContent;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private RevisionStatus status;

    @Column(name = "failure_reason")
    private String failureReason;

    // 잡을 만든 사람
    @Column(name = "requester_id", nullable = false)
    private Long requesterId;

    @CreatedDate
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @LastModifiedDate
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    private DocumentRevisionSuggestion(
            UUID jobId, Long projectId, Long meetingId, UUID documentId, String documentTitle,
            String originalContent, Long requesterId) {
        this.jobId = jobId;
        this.projectId = projectId;
        this.meetingId = meetingId;
        this.documentId = documentId;
        this.documentTitle = documentTitle;
        this.originalContent = originalContent;
        this.requesterId = requesterId;
        this.status = RevisionStatus.PENDING;
    }

    // 생성 직후는 항상 PENDING. jobId는 같은 잡 생성 호출 안에서 호출부가 동일한 값을 넘긴다
    public static DocumentRevisionSuggestion create(
            UUID jobId, Long projectId, Long meetingId, UUID documentId, String documentTitle,
            String originalContent, Long requesterId) {
        return new DocumentRevisionSuggestion(
                jobId, projectId, meetingId, documentId, documentTitle, originalContent, requesterId);
    }

    // AI 처리 시작 표시
    public void markProcessing() {
        this.status = RevisionStatus.PROCESSING;
    }

    // AI가 고친 전문을 저장하고 완료 처리
    public void complete(String suggestedContent) {
        this.suggestedContent = suggestedContent;
        this.status = RevisionStatus.COMPLETED;
    }

    // 실패 사유를 남기고 실패 처리 (본문 초과, AI 통신 실패 등)
    public void fail(String reason) {
        this.failureReason = reason;
        this.status = RevisionStatus.FAILED;
    }

    // 사용자가 승인해 문서에 반영했다는 표시
    public void apply() {
        this.status = RevisionStatus.APPLIED;
    }

    // 사용자가 거절했다는 표시 — 문서는 건드리지 않는다
    public void reject() {
        this.status = RevisionStatus.REJECTED;
    }
}
