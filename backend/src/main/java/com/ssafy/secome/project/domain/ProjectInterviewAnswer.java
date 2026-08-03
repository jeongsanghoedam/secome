package com.ssafy.secome.project.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Table(name = "project_interview_answer")
public class ProjectInterviewAnswer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    // 질문 세트는 프론트 상수라 서버가 문구를 모른다. 답변과 함께 원문을 받아 스냅샷으로 남긴다.
    // 컬럼 추가 전에 저장된 행에는 문구가 없어 nullable.
    @Column(name = "question_text", columnDefinition = "TEXT")
    private String questionText;

    @Column(name = "answer_text", columnDefinition = "TEXT")
    private String answerText;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private ProjectInterviewAnswer(Long projectId, String questionText, String answerText, int sortOrder) {
        this.projectId = projectId;
        this.questionText = questionText;
        this.answerText = answerText;
        this.sortOrder = sortOrder;
    }

    public static ProjectInterviewAnswer create(Long projectId, String questionText, String answerText, int sortOrder) {
        return new ProjectInterviewAnswer(projectId, questionText, answerText, sortOrder);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
