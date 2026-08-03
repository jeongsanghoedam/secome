package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.CreateProjectCommand;
import com.ssafy.secome.project.application.CreateProjectCommand.InterviewAnswerCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

public record CreateProjectRequest(
        @NotBlank @Size(max = 150) String projectName,
        String description,
        // 인터뷰를 건너뛰고 프로젝트를 만들 수 있다. 빈 배열도, 아예 없어도 된다.
        // 상한 20 은 질문 세트(10개 이내)보다 넉넉하다. AI 프롬프트에 통째로 실리는 값이라 무한정 받지 않는다.
        @Valid @Size(max = 20) List<InterviewAnswerRequest> interviewAnswers
) {

    // 질문 문구는 프론트 상수라 원소가 있으면 문구도 반드시 온다.
    public record InterviewAnswerRequest(
            @NotBlank @Size(max = 500) String questionText,
            // AI 전송 절단값(1,000자)과 같은 수 — 저장되는 것과 AI 가 쓰는 것을 한 계약으로 묶는다
            @Size(max = 1000) String answerText
    ) {
    }

    public CreateProjectCommand toCommand(Long leaderId) {
        List<InterviewAnswerCommand> answers = interviewAnswers == null ? List.of()
                : interviewAnswers.stream()
                        .map(a -> new InterviewAnswerCommand(a.questionText(), a.answerText()))
                        .toList();
        return new CreateProjectCommand(leaderId, projectName, description, answers);
    }
}
