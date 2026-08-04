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

    // 답이 비어 있으면 "건너뛴 질문"이다 — 질문을 봤다는 기록이라, 죽은 데이터가 아니라
    // 미완성 데이터다. AI 페이로드에도 실려 같은 질문의 재추천을 막는다.
    public boolean hasAnswer() {
        return answerText != null && !answerText.isBlank();
    }

    /**
     * 건너뛴 질문에 뒤늦게 온 답을 채운다. <b>갱신이 아니라 미완성 행의 완성</b>이다.
     *
     * <p>둘 다 불변식으로 막는다. 이미 답이 있는 행을 받으면 "덮어쓰지 않는다"는 약속이 깨지고
     * (답 있는 행의 수정은 별도 API 의 일), 빈 값을 받아들이면 미완성 상태가 그대로 남아 메서드
     * 이름이 거짓말이 된다.
     */
    public void completeAnswer(String answerText) {
        if (hasAnswer()) {
            throw new IllegalStateException("이미 답변이 있는 문답은 완성할 수 없습니다. id=" + id);
        }
        if (answerText == null || answerText.isBlank()) {
            throw new IllegalArgumentException("완성할 답변이 비어 있습니다. id=" + id);
        }
        this.answerText = answerText;
    }

    @PrePersist
    void onPersist() {
        this.createdAt = Instant.now();
    }
}
