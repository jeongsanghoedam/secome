package com.ssafy.secome.project.presentation;

import com.ssafy.secome.project.application.AppendInterviewAnswerCommand;
import com.ssafy.secome.project.application.ProjectInterviewPolicy;
import com.ssafy.secome.project.presentation.CreateProjectRequest.InterviewAnswerRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;

@Schema(description = "이번 라운드에 노출된 질문 전부. 답이 없는 질문도 함께 보낸다")
public record AppendInterviewAnswersRequest(

        /*
         * 원소에 @NotNull 을 직접 다는 것이 핵심이다. 컨테이너 원소 cascade 가 없으면 [null] 이
         * 검증을 통과해 변환 단계에서 NPE(500)가 된다 — 400 이어야 할 요청이다.
         *
         * 원소 타입은 생성 API 의 record 를 그대로 쓴다. 빈 answerText 가 "건너뜀" 표시가 되면서
         * 두 API 의 제약이 같아졌다.
         */
        @Schema(description = "노출된 질문과 답. answerText 가 비면 \"건너뜀\" 표시다")
        @NotEmpty(message = "인터뷰 답변은 최소 1건이어야 합니다.")
        @Size(max = ProjectInterviewPolicy.MAX_ANSWER_COUNT, message = "인터뷰 답변은 한 번에 {max}건을 넘을 수 없습니다.")
        List<@NotNull @Valid InterviewAnswerRequest> interviewAnswers
) {

    public List<AppendInterviewAnswerCommand> toCommands() {
        return interviewAnswers.stream()
                .map(answer -> new AppendInterviewAnswerCommand(answer.questionText(), answer.answerText()))
                .toList();
    }
}
