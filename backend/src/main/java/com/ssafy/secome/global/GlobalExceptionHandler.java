package com.ssafy.secome.global;

import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.ssafy.secome.document.application.DocumentNotFoundException;
import com.ssafy.secome.document.application.NotDocumentAuthorException;
import com.ssafy.secome.document.domain.DocumentCategory;
import com.ssafy.secome.meeting.application.*;
import com.ssafy.secome.minutes.application.MeetingMinutesConflictException;
import com.ssafy.secome.minutes.application.MeetingMinutesNotFoundException;
import com.ssafy.secome.meeting.domain.MeetingNotModifiableException;
import com.ssafy.secome.meeting.domain.MeetingStartTimeInPastException;
import com.ssafy.secome.project.application.CannotRemoveLeaderException;
import com.ssafy.secome.project.application.DuplicateProjectMemberException;
import com.ssafy.secome.project.application.NotProjectLeaderException;
import com.ssafy.secome.project.application.ProjectMemberLimitExceededException;
import com.ssafy.secome.project.application.ProjectMemberNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorResponse> handleValidation(
            MethodArgumentNotValidException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.COMMON_001, request);
    }

    // 본문 JSON 자체를 못 읽는 경우(타입 불일치, 잘못된 enum 값, 깨진 JSON).
    // 없으면 Spring 기본 400 이 나가서 공통 형식의 code 가 빠진다.
    // 카테고리 오타는 DOC_003 으로 구분해준다 — 프론트가 "필수값 누락"과 섞이면 안내를 못 한다.
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErrorResponse> handleUnreadableBody(
            HttpMessageNotReadableException e,
            HttpServletRequest request
    ) {
        if (isInvalidCategory(e)) {
            return build(ErrorCode.DOC_003, request);
        }
        return build(ErrorCode.COMMON_001, request);
    }

    private boolean isInvalidCategory(HttpMessageNotReadableException e) {
        return e.getCause() instanceof InvalidFormatException cause
                && cause.getTargetType() == DocumentCategory.class;
    }

    @ExceptionHandler(NotProjectMemberException.class)
    public ResponseEntity<ErrorResponse> handleNotProjectMember(
            NotProjectMemberException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_004, request);
    }

    @ExceptionHandler(MeetingNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleMeetingNotFound(
            MeetingNotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_001, request);
    }

    @ExceptionHandler(NotHostException.class)
    public ResponseEntity<ErrorResponse> handleNotHost(
            NotHostException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.AUTH_005, request);
    }

    @ExceptionHandler(NotInvitedException.class)
    public ResponseEntity<ErrorResponse> handleNotInvited(
            NotInvitedException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_005, request);
    }

    @ExceptionHandler(ParticipantNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleParticipantNotFound(
            ParticipantNotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_007, request);
    }

    @ExceptionHandler(MeetingNotOpenException.class)
    public ResponseEntity<ErrorResponse> handleMeetingNotOpen(
            MeetingNotOpenException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_011, request);
    }

    @ExceptionHandler(MeetingFullException.class)
    public ResponseEntity<ErrorResponse> handleMeetingFull(
            MeetingFullException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_006, request);
    }

    @ExceptionHandler(LiveKitCommunicationException.class)
    public ResponseEntity<ErrorResponse> handleLiveKitCommunication(
            LiveKitCommunicationException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.COMMON_500, request);
    }

    @ExceptionHandler(NotMeetingParticipantException.class)
    public ResponseEntity<ErrorResponse> handleNotMeetingParticipant(
            NotMeetingParticipantException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_005, request);
    }

    @ExceptionHandler(MeetingStartTimeInPastException.class)
    public ResponseEntity<ErrorResponse> handleMeetingStartTimeInPast(
            MeetingStartTimeInPastException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_009, request);
    }

    @ExceptionHandler(MeetingNotModifiableException.class)
    public ResponseEntity<ErrorResponse> handleMeetingNotModifiable(
            MeetingNotModifiableException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MEETING_010, request);
    }

    @ExceptionHandler(NotFoundException.class)
    public ResponseEntity<ErrorResponse> handleNotFound(
            NotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.COMMON_004, request);
    }

    @ExceptionHandler(NotProjectLeaderException.class)
    public ResponseEntity<ErrorResponse> handleNotProjectLeader(
            NotProjectLeaderException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.PROJECT_001, request);
    }

    @ExceptionHandler(DuplicateProjectMemberException.class)
    public ResponseEntity<ErrorResponse> handleDuplicateProjectMember(
            DuplicateProjectMemberException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.PROJECT_002, request);
    }

    @ExceptionHandler(ProjectMemberLimitExceededException.class)
    public ResponseEntity<ErrorResponse> handleProjectMemberLimitExceeded(
            ProjectMemberLimitExceededException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.PROJECT_003, request);
    }

    @ExceptionHandler(ProjectMemberNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleProjectMemberNotFound(
            ProjectMemberNotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.PROJECT_004, request);
    }

    @ExceptionHandler(CannotRemoveLeaderException.class)
    public ResponseEntity<ErrorResponse> handleCannotRemoveLeader(
            CannotRemoveLeaderException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.PROJECT_005, request);
    }

    // meeting.application.* 와일드카드로 들어오는 같은 이름과 구분하기 위해 완전한 이름을 쓴다 (209번째 줄 참고)
    @ExceptionHandler(com.ssafy.secome.project.application.NotProjectMemberException.class)
    public ResponseEntity<ErrorResponse> handleNotProjectMemberOnProject(
            com.ssafy.secome.project.application.NotProjectMemberException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.PROJECT_006, request);
    }

    @ExceptionHandler(DocumentNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleDocumentNotFound(
            DocumentNotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.DOC_001, request);
    }

    @ExceptionHandler(NotDocumentAuthorException.class)
    public ResponseEntity<ErrorResponse> handleNotDocumentAuthor(
            NotDocumentAuthorException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.DOC_002, request);
    }

    // 이름이 meeting 쪽 NotProjectMemberException 과 같다. import 하면 위쪽
    // meeting.application.* 와일드카드로 해석되던 핸들러가 조용히 이 타입으로 바뀌므로
    // 완전한 이름을 쓴다. (meeting 은 MEETING_004, document 는 DOC_004)
    @ExceptionHandler(com.ssafy.secome.document.application.NotProjectMemberException.class)
    public ResponseEntity<ErrorResponse> handleNotDocumentProjectMember(
            com.ssafy.secome.document.application.NotProjectMemberException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.DOC_004, request);
    }

    @ExceptionHandler(MeetingMinutesNotFoundException.class)
    public ResponseEntity<ErrorResponse> handleMeetingMinutesNotFound(
            MeetingMinutesNotFoundException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MINUTES_001, request);
    }

    @ExceptionHandler(MeetingMinutesConflictException.class)
    public ResponseEntity<ErrorResponse> handleMeetingMinutesConflict(
            MeetingMinutesConflictException e,
            HttpServletRequest request
    ) {
        return build(ErrorCode.MINUTES_002, request);
    }

    private ResponseEntity<ErrorResponse> build(
            ErrorCode errorCode,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, request.getRequestURI()));
    }
}
