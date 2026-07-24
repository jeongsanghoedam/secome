package com.ssafy.secome.global;

import com.ssafy.secome.meeting.application.*;
import com.ssafy.secome.meeting.domain.MeetingNotModifiableException;
import com.ssafy.secome.meeting.domain.MeetingStartTimeInPastException;
import com.ssafy.secome.project.application.CannotRemoveLeaderException;
import com.ssafy.secome.project.application.DuplicateProjectMemberException;
import com.ssafy.secome.project.application.NotProjectLeaderException;
import com.ssafy.secome.project.application.ProjectMemberLimitExceededException;
import com.ssafy.secome.project.application.ProjectMemberNotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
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

    private ResponseEntity<ErrorResponse> build(
            ErrorCode errorCode,
            HttpServletRequest request
    ) {
        return ResponseEntity.status(errorCode.getStatus())
                .body(ErrorResponse.of(errorCode, request.getRequestURI()));
    }
}
