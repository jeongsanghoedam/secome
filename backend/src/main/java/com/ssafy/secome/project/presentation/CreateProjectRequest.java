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
        @Valid List<InterviewAnswerRequest> interviewAnswers
) {

    public record InterviewAnswerRequest(@NotBlank String questionKey, String answerText) {
    }

    public CreateProjectCommand toCommand(Long leaderId) {
        List<InterviewAnswerCommand> answers = interviewAnswers == null ? List.of()
                : interviewAnswers.stream()
                        .map(a -> new InterviewAnswerCommand(a.questionKey(), a.answerText()))
                        .toList();
        return new CreateProjectCommand(leaderId, projectName, description, answers);
    }
}
