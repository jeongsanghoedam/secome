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

    @Column(name = "question_key", nullable = false, length = 50)
    private String questionKey;

    @Column(name = "answer_text", columnDefinition = "TEXT")
    private String answerText;

    @Column(name = "sort_order", nullable = false)
    private int sortOrder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    private ProjectInterviewAnswer(Long projectId, String questionKey, String answerText, int sortOrder) {
        this.projectId = projectId;
        this.questionKey = questionKey;
        this.answerText = answerText;
        this.sortOrder = sortOrder;
    }

    public static ProjectInterviewAnswer create(Long projectId, String questionKey, String answerText, int sortOrder) {
        return new ProjectInterviewAnswer(projectId, questionKey, answerText, sortOrder);
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
