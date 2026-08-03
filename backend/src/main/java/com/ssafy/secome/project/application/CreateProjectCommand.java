package com.ssafy.secome.project.application;

import java.util.List;

public record CreateProjectCommand(
        Long leaderId,
        String projectName,
        String description,
        List<InterviewAnswerCommand> interviewAnswers
) {

    public record InterviewAnswerCommand(String questionText, String answerText) {
    }
}
