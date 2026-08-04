package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.CreateProjectCommand;
import com.ssafy.secome.project.application.CreateProjectCommand.InterviewAnswerCommand;
import com.ssafy.secome.project.application.ProjectInterviewPolicy;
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
    // 상한은 ProjectInterviewPolicy 를 참조한다 — AI 페이로드를 다듬는 쪽과 같은 수여야
    // "저장되는 것 = AI 가 쓰는 것"이 성립하는데, 리터럴로 두면 한쪽만 바뀔 수 있다.
    public record InterviewAnswerRequest(
            @NotBlank @Size(max = ProjectInterviewPolicy.QUESTION_TEXT_MAX_LENGTH) String questionText,
            @Size(max = ProjectInterviewPolicy.ANSWER_TEXT_MAX_LENGTH) String answerText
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
