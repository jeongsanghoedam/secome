package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.CreateProjectCommand;
import com.ssafy.secome.project.application.CreateProjectCommand.InterviewAnswerCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;

public record CreateProjectRequest(
        @NotBlank String projectName,
        String description,
        @NotEmpty @Valid List<InterviewAnswerRequest> interviewAnswers
) {

    public record InterviewAnswerRequest(@NotBlank String questionKey, String answerText) {
    }

    public CreateProjectCommand toCommand(Long leaderId) {
        List<InterviewAnswerCommand> answers = interviewAnswers.stream()
                .map(a -> new InterviewAnswerCommand(a.questionKey(), a.answerText()))
                .toList();
        return new CreateProjectCommand(leaderId, projectName, description, answers);
    }
}
